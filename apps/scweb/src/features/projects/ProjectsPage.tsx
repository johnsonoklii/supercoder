import { useId, useState } from "react";
import type { SubmitEvent } from "react";
import { Link, useNavigate } from "react-router-dom";
import { useQuery, useQueryClient } from "@tanstack/react-query";
import {
  Plus,
  Search,
  ArrowUpRight,
  GitBranch,
  FolderKanban,
  Archive,
} from "lucide-react";
import { api } from "../../shared/api";
import type { Project } from "../../shared/types";
import {
  Empty,
  ErrorNotice,
  Field,
  Loading,
  Modal,
  Submit,
} from "../../shared/ui";
import { useAction } from "../../shared/useAction";
import { useWorkspace } from "../workspaces/hooks";
import { PageLayout } from "../workspaces/PageLayout";

export function ProjectsPage() {
  const workspace = useWorkspace();
  const [search, setSearch] = useState("");
  const [create, setCreate] = useState(false);
  const projects = useQuery({
    queryKey: ["projects", workspace.id],
    queryFn: ({ signal }) =>
      api<Project[]>(
        `/workspaces/${workspace.id}/projects`,
        "GET",
        undefined,
        signal,
      ),
  });
  const filtered = projects.data?.filter((project) =>
    `${project.name} ${project.projectKey}`
      .toLowerCase()
      .includes(search.toLowerCase()),
  );
  return (
    <PageLayout
      title="项目列表"
      badge={`${filtered?.length ?? 0} 个项目`}
      className="project-list-page"
      filtered={!!search}
      controls={
        <label className="search">
          <Search size={17} />
          <input
            aria-label="搜索项目"
            placeholder="搜索项目名称或标识"
            value={search}
            onChange={(event) => setSearch(event.target.value)}
          />
        </label>
      }
      actions={
        <>
          <Link
            className="header-icon-action"
            aria-label="已归档项目"
            title="已归档项目"
            to={`/workspaces/${workspace.id}/archives/projects`}
          >
            <Archive size={16} />
            <span className="header-action-label">已归档项目</span>
          </Link>
          <button
            className="primary header-icon-action"
            aria-label="创建项目"
            title="创建项目"
            onClick={() => setCreate(true)}
          >
            <Plus size={17} />
            <span className="header-action-label">创建项目</span>
          </button>
        </>
      }
    >
      <ErrorNotice error={projects.error} />
      {projects.isPending ? (
        <Loading />
      ) : filtered?.length ? (
        <div className="project-grid">
          {filtered.map((project) => (
            <Link
              className="project-card"
              key={project.id}
              to={`/workspaces/${workspace.id}/projects/${project.id}/tasks`}
            >
              <div className="card-top">
                <span className="project-icon">
                  <FolderKanban size={22} />
                </span>
                <span className="code">{project.projectKey}</span>
                <ArrowUpRight size={18} />
              </div>
              <h2>{project.name}</h2>
              <p>{project.description || "还没有项目描述"}</p>
              <div className="project-repository">
                <GitBranch size={14} />
                <span>{project.repositoryUrl || "尚未填写仓库地址"}</span>
              </div>
              <footer>
                <span>{project.taskCount} 个任务</span>
                <span>
                  <GitBranch size={14} />
                  {project.defaultBranch}
                </span>
              </footer>
            </Link>
          ))}
        </div>
      ) : (
        <Empty title={search ? "没有找到匹配的项目" : "从第一个项目开始"}>
          <p className="muted">创建项目，再邀请成员一起分解和完成任务。</p>
          <button onClick={() => setCreate(true)}>创建项目</button>
        </Empty>
      )}
      {create && (
        <Modal title="创建项目" onClose={() => setCreate(false)}>
          <ProjectForm onDone={() => setCreate(false)} />
        </Modal>
      )}
    </PageLayout>
  );
}

export function ProjectForm({
  project,
  onDone,
}: {
  project?: Project;
  onDone?: () => void;
}) {
  const workspace = useWorkspace();
  const client = useQueryClient();
  const navigate = useNavigate();
  const action = useAction();
  const [saved, setSaved] = useState(false);
  const [projectKey, setProjectKey] = useState(project?.projectKey ?? "");
  const [keyError, setKeyError] = useState("");
  const keyErrorId = useId();
  async function submit(event: SubmitEvent<HTMLFormElement>) {
    event.preventDefault();
    const input = Object.fromEntries(new FormData(event.currentTarget));
    setSaved(false);
    await action.run(async () => {
      const result = await api<Project>(
        project
          ? `/projects/${project.id}`
          : `/workspaces/${workspace.id}/projects`,
        project ? "PATCH" : "POST",
        input,
      );
      await Promise.all([
        client.invalidateQueries({ queryKey: ["personal-tasks"] }),
        client.invalidateQueries({ queryKey: ["projects", workspace.id] }),
        client.invalidateQueries({ queryKey: ["project", result.id] }),
      ]);
      onDone?.();
      setSaved(true);
      if (!project)
        navigate(`/workspaces/${workspace.id}/projects/${result.id}/tasks`);
    });
  }
  return (
    <form onSubmit={submit}>
      <Field label="项目名称">
        <input
          name="name"
          defaultValue={project?.name}
          maxLength={100}
          required
        />
      </Field>
      <Field
        label="项目标识"
        hint="填写 2–12 位字母或数字，以字母开头，不含空格或连字符。例如填 WEB，任务将自动编号为 WEB-1、WEB-2；创建后不可修改。"
      >
        <input
          name="projectKey"
          value={projectKey}
          pattern="[A-Za-z][A-Za-z0-9]{1,11}"
          maxLength={12}
          autoCapitalize="characters"
          spellCheck={false}
          required
          disabled={!!project}
          placeholder="例如 WEB"
          title="2–12 位字母或数字，以字母开头，例如 WEB；不要填写任务编号 WEB-1"
          aria-invalid={!!keyError}
          aria-describedby={keyError ? keyErrorId : undefined}
          onChange={(event) => {
            setProjectKey(event.target.value.toUpperCase());
            setKeyError("");
          }}
          onInvalid={(event) => {
            event.preventDefault();
            setKeyError(
              event.currentTarget.validity.valueMissing
                ? "请填写项目标识，例如 WEB。"
                : "项目标识需为 2–12 位字母或数字，以字母开头，不含连字符。请填 WEB，而不是任务编号 WEB-1。",
            );
            event.currentTarget.focus();
          }}
        />
      </Field>
      {keyError && (
        <p id={keyErrorId} className="error" role="alert">
          {keyError}
        </p>
      )}
      {!project && /^[A-Z][A-Z0-9]{1,11}$/.test(projectKey) && (
        <p className="muted" aria-live="polite">
          任务编号预览：{projectKey}-1、{projectKey}-2
        </p>
      )}
      <Field label="项目描述">
        <textarea
          name="description"
          defaultValue={project?.description}
          rows={3}
          maxLength={5000}
        />
      </Field>
      <Field
        label="代码仓库地址（选填）"
        hint="当前仅记录仓库信息，尚未连接或拉取代码。"
      >
        <input
          name="repositoryUrl"
          defaultValue={project?.repositoryUrl}
          placeholder="https://github.com/team/repo"
          maxLength={500}
        />
      </Field>
      <Field label="默认分支">
        <input
          name="defaultBranch"
          defaultValue={project?.defaultBranch ?? "main"}
          required
          maxLength={100}
        />
      </Field>
      <ErrorNotice error={action.error} />
      {saved && (
        <p className="success" role="status">
          项目已保存
        </p>
      )}
      <div className="form-actions">
        <Submit pending={action.pending}>
          {project ? "保存项目" : "创建项目"}
        </Submit>
      </div>
    </form>
  );
}
