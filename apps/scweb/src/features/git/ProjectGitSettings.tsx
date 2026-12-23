import { useState } from "react";
import type { SubmitEvent } from "react";
import { useQuery, useQueryClient } from "@tanstack/react-query";
import { ArrowUpRight, GitBranch, Link2, Unplug } from "lucide-react";
import { api } from "../../shared/api";
import type { Project } from "../../shared/types";
import { ErrorNotice, Field, Loading } from "../../shared/ui";
import { useAction } from "../../shared/useAction";
import { ConfirmDialog } from "../../shared/ConfirmDialog";
import { SettingsSection } from "../settings/SettingsLayout";
import { gitConnectionQueryOptions } from "./queries";
import type { GitConnection } from "./queries";
import "./git.css";

export function ProjectGitSettings({ project }: { project: Project }) {
  const connection = useQuery(gitConnectionQueryOptions(project.id));
  return (
    <SettingsSection
      title="代码仓库"
      description="绑定 GitHub 仓库，让新任务自动获得开发分支。"
      icon={<GitBranch size={17} />}
    >
      {connection.isPending ? (
        <Loading />
      ) : connection.error ? (
        <ErrorNotice error={connection.error} />
      ) : (
        <GitConnectionForm
          key={`${project.id}:${connection.data.version}`}
          project={project}
          connection={connection.data}
        />
      )}
    </SettingsSection>
  );
}

function GitConnectionForm({
  project,
  connection,
}: {
  project: Project;
  connection: GitConnection;
}) {
  const client = useQueryClient();
  const action = useAction();
  const [disconnecting, setDisconnecting] = useState(false);
  const [token, setToken] = useState("");
  const [saved, setSaved] = useState(false);

  async function refresh() {
    await Promise.all([
      client.invalidateQueries({ queryKey: ["git-connection", project.id] }),
      client.invalidateQueries({ queryKey: ["project", project.id] }),
      client.invalidateQueries({ queryKey: ["projects", project.workspaceId] }),
      client.invalidateQueries({
        queryKey: ["activities", "projects", project.id],
      }),
    ]);
  }

  async function submit(event: SubmitEvent<HTMLFormElement>) {
    event.preventDefault();
    const fields = new FormData(event.currentTarget);
    await action.run(async () => {
      await api<GitConnection>(`/projects/${project.id}/git`, "PUT", {
        repositoryUrl: fields.get("repositoryUrl"),
        defaultBranch: fields.get("defaultBranch"),
        autoCreate: fields.get("autoCreate") === "on",
        token,
        version: connection.version,
      });
      setToken("");
      setSaved(true);
      await refresh();
    });
  }

  async function disconnect() {
    await api(`/projects/${project.id}/git/disconnect`, "POST", {
      version: connection.version,
    });
    setToken("");
    await refresh();
  }

  return (
    <>
      <form className="git-connection-form" onSubmit={submit}>
        <div className="git-connection-status" role="status">
          <span
            className={`badge${connection.connected ? " git-connected" : ""}`}
          >
            {connection.connected ? "已连接 GitHub" : "尚未授权"}
          </span>
          {connection.connected && (
            <a href={connection.repositoryUrl} target="_blank" rel="noreferrer">
              {connection.fullName}
              <ArrowUpRight size={13} />
            </a>
          )}
        </div>
        <fieldset disabled={action.pending}>
          <div className="settings-repository-row">
            <Field label="代码仓库地址">
              <input
                name="repositoryUrl"
                type="url"
                required
                maxLength={500}
                defaultValue={connection.repositoryUrl}
                placeholder="https://github.com/team/repo"
                spellCheck={false}
              />
            </Field>
            <Field label="基线分支">
              <input
                name="defaultBranch"
                required
                maxLength={100}
                defaultValue={connection.defaultBranch || "main"}
                spellCheck={false}
              />
            </Field>
          </div>
          <Field
            label="GitHub Token"
            hint={
              connection.connected
                ? "已安全保存。留空继续使用原 Token，填写新值可更换。"
                : "仅授权目标仓库，并开启 Contents 读写权限。Token 保存后不会回显。"
            }
          >
            <input
              name="gitToken"
              type="password"
              autoComplete="new-password"
              value={token}
              onChange={(event) => {
                setToken(event.target.value);
                action.clearError();
                setSaved(false);
              }}
              required={!connection.connected}
              maxLength={2000}
              placeholder={
                connection.connected ? "已保存，留空保持不变" : "github_pat_…"
              }
            />
          </Field>
          <label className="git-checkbox">
            <input
              name="autoCreate"
              type="checkbox"
              defaultChecked={
                connection.connected ? connection.autoCreate : true
              }
            />
            <span>自动在 GitHub 创建任务分支</span>
          </label>
          <p className="settings-field-note">
            每个任务都必须有分支名称，留空自动生成；开启后同步创建远程分支。
          </p>
          <ErrorNotice error={action.error} />
          {saved && (
            <p role="status" className="git-success">
              仓库授权已验证并保存。
            </p>
          )}
          <div className="git-form-actions">
            <button type="submit" className="primary" disabled={action.pending}>
              <Link2 size={15} />
              {action.pending
                ? "正在验证…"
                : connection.connected
                  ? "验证并保存授权"
                  : "验证并绑定仓库"}
            </button>
            {connection.connected && (
              <button
                type="button"
                disabled={action.pending}
                onClick={() => setDisconnecting(true)}
              >
                <Unplug size={15} />
                断开授权
              </button>
            )}
            <a
              href="https://github.com/settings/personal-access-tokens/new"
              target="_blank"
              rel="noreferrer"
            >
              创建 Token
              <ArrowUpRight size={13} />
            </a>
          </div>
        </fieldset>
      </form>
      {disconnecting && (
        <ConfirmDialog
          title="断开 GitHub 授权"
          confirmLabel="断开授权"
          danger
          description="移除平台保存的 Token 并关闭自动创建分支。现有任务和远程分支保留，之后可以重新绑定。已发往 GitHub 的请求可能仍会完成。"
          onConfirm={disconnect}
          onClose={() => setDisconnecting(false)}
        />
      )}
    </>
  );
}
