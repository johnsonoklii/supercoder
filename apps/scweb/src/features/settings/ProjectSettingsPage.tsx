import { useId, useState } from "react";
import type { SubmitEvent } from "react";
import { Link, useNavigate } from "react-router-dom";
import { useQueryClient } from "@tanstack/react-query";
import { Archive, ArrowUpRight, FolderKanban, History } from "lucide-react";
import { api } from "../../shared/api";
import type { Project } from "../../shared/types";
import { Empty, ErrorNotice, Field, Loading } from "../../shared/ui";
import { useAction } from "../../shared/useAction";
import { ConfirmDialog } from "../../shared/ConfirmDialog";
import { ActivityFeed } from "../activity/ActivityFeed";
import { useProject, useWorkspace } from "../workspaces/hooks";
import { PageLayout } from "../workspaces/PageLayout";
import { SettingsLayout, SettingsSection } from "./SettingsLayout";
import { ProjectGitSettings } from "../git/ProjectGitSettings";

function projectValues(project: Project) {
  return {
    name: project.name,
    description: project.description,
  };
}

export function ProjectSettings() {
  const project = useProject();
  if (project.isPending || project.error || !project.data)
    return (
      <PageLayout title="项目设置">
        {project.isPending ? (
          <Loading />
        ) : (
          <ErrorNotice error={project.error} />
        )}
      </PageLayout>
    );
  if (project.data.role !== "ADMIN")
    return (
      <PageLayout title="项目设置" context={project.data.name} badge="只读">
        <Empty title="项目设置仅管理员可修改" />
      </PageLayout>
    );
  return (
    <ProjectSettingsContent key={project.data.id} project={project.data} />
  );
}

function ProjectSettingsContent({ project }: { project: Project }) {
  const workspace = useWorkspace();
  const client = useQueryClient();
  const navigate = useNavigate();
  const formId = useId();
  const action = useAction();
  const [baseline, setBaseline] = useState(() => projectValues(project));
  const [values, setValues] = useState(baseline);
  const [saved, setSaved] = useState(false);
  const [archiving, setArchiving] = useState(false);
  const dirty = (Object.keys(values) as (keyof typeof values)[]).some(
    (field) => values[field] !== baseline[field],
  );

  function change(field: keyof typeof values, value: string) {
    action.clearError();
    setValues((previous) => ({ ...previous, [field]: value }));
    setSaved(false);
  }

  function reset() {
    action.clearError();
    setValues(baseline);
    setSaved(false);
  }

  async function submit(event: SubmitEvent<HTMLFormElement>) {
    event.preventDefault();
    if (!dirty) return;
    await action.run(async () => {
      const result = await api<Project>(`/projects/${project.id}`, "PATCH", {
        ...values,
        repositoryUrl: project.repositoryUrl,
        defaultBranch: project.defaultBranch,
      });
      const next = projectValues(result);
      setValues(next);
      setBaseline(next);
      setSaved(true);
      await Promise.all([
        client.invalidateQueries({ queryKey: ["projects", workspace.id] }),
        client.invalidateQueries({ queryKey: ["project", project.id] }),
        client.invalidateQueries({ queryKey: ["personal-tasks"] }),
        client.invalidateQueries({
          queryKey: ["activities", "projects", project.id],
        }),
      ]);
    });
  }

  async function archive(reason: string) {
    await api(
      `/projects/${project.id}?reason=${encodeURIComponent(reason)}`,
      "DELETE",
    );
    await Promise.all([
      client.invalidateQueries({ queryKey: ["projects", workspace.id] }),
      client.invalidateQueries({ queryKey: ["personal-tasks"] }),
      client.invalidateQueries({ queryKey: ["archives"] }),
    ]);
    navigate(`/workspaces/${workspace.id}/projects`);
  }

  return (
    <SettingsLayout
      title="项目设置"
      context={project.name}
      save={{
        formId,
        label: "保存项目",
        dirty,
        pending: action.pending,
        savedMessage: saved ? "项目已保存" : null,
        onReset: reset,
      }}
      overview={
        <>
          <form
            id={formId}
            className="settings-form"
            onSubmit={submit}
            aria-busy={action.pending}
          >
            <ErrorNotice error={action.error} />
            <fieldset disabled={action.pending}>
              <SettingsSection
                title="基本信息"
                description="设置项目的名称、标识与说明。"
                icon={<FolderKanban size={17} />}
              >
                <div className="settings-name-row">
                  <Field label="项目名称">
                    <input
                      name="name"
                      value={values.name}
                      onChange={(event) => change("name", event.target.value)}
                      maxLength={100}
                      required
                    />
                  </Field>
                  <Field label="项目标识" hint="创建后不可修改">
                    <input
                      className="settings-project-key"
                      value={project.projectKey}
                      readOnly
                    />
                  </Field>
                </div>
                <Field label="项目描述">
                  <textarea
                    name="description"
                    value={values.description}
                    onChange={(event) =>
                      change("description", event.target.value)
                    }
                    rows={3}
                    maxLength={5000}
                    placeholder="简要介绍项目目标，帮助成员了解这个项目"
                  />
                </Field>
              </SettingsSection>
            </fieldset>
          </form>
          <ProjectGitSettings project={project} />
          <SettingsSection
            title="项目归档"
            description="暂时收起已结束的项目，保留全部历史。"
            icon={<Archive size={17} />}
            className="settings-archive-section"
          >
            <div className="settings-archive-card">
              <div>
                <h3>归档项目</h3>
                <p>
                  完成或归档所有未完成任务后，可将项目归档。项目、讨论与活动记录都会保留。
                </p>
                <Link to={`/workspaces/${workspace.id}/archives/projects`}>
                  查看已归档项目
                  <ArrowUpRight size={13} />
                </Link>
              </div>
              <button
                type="button"
                className="danger"
                disabled={action.pending}
                onClick={() => setArchiving(true)}
              >
                <Archive size={15} />
                归档项目
              </button>
            </div>
          </SettingsSection>
          {archiving && (
            <ConfirmDialog
              title="归档项目"
              confirmLabel="确认归档"
              danger
              description={`归档「${project.name}」后，项目将从列表隐藏，原有数据保留，可在已归档项目中恢复。${dirty ? "尚未保存的更改不会提交。" : ""}`}
              reason={{ required: false }}
              onConfirm={archive}
              onClose={() => setArchiving(false)}
            />
          )}
        </>
      }
      history={
        <SettingsSection
          title="项目活动记录"
          description="查看项目的重要变更和操作记录。"
          icon={<History size={17} />}
        >
          <ActivityFeed kind="projects" id={project.id} />
        </SettingsSection>
      }
    />
  );
}
