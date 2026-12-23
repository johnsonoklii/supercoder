import { useId, useState } from "react";
import type { SubmitEvent } from "react";
import { Link } from "react-router-dom";
import { useQueryClient } from "@tanstack/react-query";
import {
  Building2,
  ChevronRight,
  FolderKanban,
  History,
  Users,
} from "lucide-react";
import { api } from "../../shared/api";
import type { Workspace } from "../../shared/types";
import { ErrorNotice, Field } from "../../shared/ui";
import { useAction } from "../../shared/useAction";
import { ActivityFeed } from "../activity/ActivityFeed";
import { useWorkspace } from "../workspaces/hooks";
import { SettingsLayout, SettingsSection } from "./SettingsLayout";

export function WorkspaceSettings() {
  const workspace = useWorkspace();
  return <WorkspaceSettingsContent key={workspace.id} />;
}

function WorkspaceSettingsContent() {
  const workspace = useWorkspace();
  const client = useQueryClient();
  const action = useAction();
  const formId = useId();
  const [baseline, setBaseline] = useState(workspace.name);
  const [name, setName] = useState(workspace.name);
  const [saved, setSaved] = useState(false);
  const admin = workspace.role === "ADMIN";
  const dirty = name !== baseline;

  async function submit(event: SubmitEvent<HTMLFormElement>) {
    event.preventDefault();
    if (!admin || !dirty) return;
    await action.run(async () => {
      const result = await api<Workspace>(
        `/workspaces/${workspace.id}`,
        "PATCH",
        { name },
      );
      setName(result.name);
      setBaseline(result.name);
      setSaved(true);
      await Promise.all([
        client.invalidateQueries({ queryKey: ["workspaces"] }),
        client.invalidateQueries({
          queryKey: ["activities", "workspaces", workspace.id],
        }),
      ]);
    });
  }

  function reset() {
    action.clearError();
    setName(baseline);
    setSaved(false);
  }

  return (
    <SettingsLayout
      title="工作空间设置"
      context={workspace.name}
      readOnly={!admin}
      save={
        admin
          ? {
              formId,
              label: "保存工作空间",
              dirty,
              pending: action.pending,
              savedMessage: saved ? "已保存" : null,
              onReset: reset,
            }
          : undefined
      }
      overview={
        <>
          <form
            id={formId}
            className="settings-form"
            onSubmit={submit}
            aria-busy={action.pending}
          >
            <ErrorNotice error={action.error} />
            <fieldset disabled={!admin || action.pending}>
              <SettingsSection
                title="空间资料"
                description="工作空间是团队共享项目与协作的地方。"
                icon={<Building2 size={17} />}
              >
                <div className="settings-workspace-name">
                  <span className="settings-workspace-tile" aria-hidden="true">
                    {workspace.name.slice(0, 1)}
                  </span>
                  <Field label="工作空间名称">
                    <input
                      name="name"
                      value={name}
                      onChange={(event) => {
                        action.clearError();
                        setName(event.target.value);
                        setSaved(false);
                      }}
                      maxLength={100}
                      required
                    />
                  </Field>
                </div>
                <p className="settings-field-note">
                  {admin
                    ? "修改后，所有空间成员都会看到新的名称。"
                    : "仅工作空间管理员可以修改空间资料。"}
                </p>
              </SettingsSection>
            </fieldset>
          </form>
          <SettingsSection
            title="成员与访问"
            description="工作空间与项目的成员权限分别管理。"
            icon={<Users size={17} />}
          >
            <div className="settings-action-list">
              <Link
                className="settings-action-row"
                to={`/workspaces/${workspace.id}/members`}
              >
                <Users size={17} />
                <span>
                  <strong>{admin ? "管理空间成员" : "查看空间成员"}</strong>
                  <small>查看成员与空间角色</small>
                </span>
                <ChevronRight size={16} />
              </Link>
              <Link
                className="settings-action-row"
                to={`/workspaces/${workspace.id}/projects`}
              >
                <FolderKanban size={17} />
                <span>
                  <strong>查看项目</strong>
                  <small>进入项目管理任务与项目设置</small>
                </span>
                <ChevronRight size={16} />
              </Link>
            </div>
            <p className="settings-field-note">
              加入空间不会自动获得项目权限，需要由项目管理员单独添加。
            </p>
          </SettingsSection>
        </>
      }
      history={
        admin ? (
          <SettingsSection
            title="空间活动记录"
            description="查看空间资料、成员与权限的重要变更。"
            icon={<History size={17} />}
          >
            <ActivityFeed kind="workspaces" id={workspace.id} />
          </SettingsSection>
        ) : undefined
      }
    />
  );
}
