import { useState } from "react";
import { Link } from "react-router-dom";
import type { SubmitEvent } from "react";
import { useQuery, useQueryClient } from "@tanstack/react-query";
import { api, ApiError } from "../../shared/api";
import { statuses } from "../../shared/types";
import type { Issue, Member, Project, Status } from "../../shared/types";
import { ErrorNotice, Field, Submit } from "../../shared/ui";
import { useAction } from "../../shared/useAction";
import { ConfirmDialog } from "../../shared/ConfirmDialog";
import { useTaskMembership } from "./hooks";
import {
  gitBranchQueryOptions,
  gitConnectionQueryOptions,
} from "../git/queries";
import "../git/git.css";

export function IssueForm({
  project,
  issue,
  parent,
  initialStatus = "BACKLOG",
  initialAssigneeId,
  onDone,
}: {
  project: Project;
  issue?: Issue;
  parent?: Issue;
  initialStatus?: Status;
  initialAssigneeId?: string;
  onDone: (issue: Issue) => void;
}) {
  const client = useQueryClient();
  const action = useAction();
  const [version, setVersion] = useState(issue?.version);
  const [confirmRetry, setConfirmRetry] = useState(false);
  const [kind, setKind] = useState<Issue["kind"]>(issue?.kind ?? "DEVELOPMENT");
  const connection = useQuery({
    ...gitConnectionQueryOptions(project.id),
    enabled: !issue && kind === "DEVELOPMENT",
  });
  const branch = useQuery(gitBranchQueryOptions(issue?.id));
  const autoCreate = !!connection.data?.connected && connection.data.autoCreate;
  const managedBranch =
    !!issue &&
    (branch.isPending || !!branch.error || branch.data?.state !== "UNMANAGED");
  const membership = useTaskMembership(issue?.id ?? parent?.id);
  const members = useQuery({
    queryKey: ["members", `/projects/${project.id}`],
    queryFn: ({ signal }) =>
      api<Member[]>(
        `/projects/${project.id}/members`,
        "GET",
        undefined,
        signal,
      ),
  });
  const needsMembership = !!issue || !!parent;
  const canAssign =
    !needsMembership || (issue ? membership.data?.canAssign : true);
  const assignmentHint = membership.data?.coordinationLocked
    ? "正在参与跨项目协作，解除关联后才能转交负责人；任务成员按本项目独立管理。"
    : parent || issue?.parentId
      ? "父子任务共享成员，指定负责人后会自动加入同组成员。"
      : kind === "COORDINATION"
        ? "负责人组织共同方案与整体验收；其他项目负责人通过接受协作邀请加入主群。"
        : needsMembership && !membership.data?.canManage
          ? "仅负责人可转交；新增协作者请联系任务负责人或项目管理员。"
          : "指定负责人后，会自动加入当前任务成员。";
  const availableAssignees =
    !needsMembership || membership.data?.canManage
      ? members.data
      : members.data?.filter((member) =>
          membership.data?.members.some(
            (participant) => participant.id === member.id,
          ),
        );
  async function submit(event: SubmitEvent<HTMLFormElement>) {
    event.preventDefault();
    const input = {
      ...Object.fromEntries(new FormData(event.currentTarget)),
      ...(!canAssign && issue ? { assigneeId: issue.assigneeId } : {}),
      version,
      parentId: parent?.id ?? issue?.parentId,
      kind,
    };
    await action.run(async () => {
      const result = await api<Issue>(
        issue ? `/issues/${issue.id}` : `/projects/${project.id}/issues`,
        issue ? "PATCH" : "POST",
        input,
      );
      await Promise.all([
        client.invalidateQueries({ queryKey: ["personal-tasks"] }),
        client.invalidateQueries({ queryKey: ["issues", project.id] }),
        client.invalidateQueries({ queryKey: ["issue", result.id] }),
        client.invalidateQueries({ queryKey: ["task-members"] }),
        client.invalidateQueries({ queryKey: ["coordination-index"] }),
        client.invalidateQueries({
          queryKey: ["projects", project.workspaceId],
        }),
      ]);
      onDone(result);
    });
  }
  async function refreshVersion() {
    if (!issue) return;
    const latest = await api<Issue>(`/issues/${issue.id}`);
    setVersion(latest.version);
    client.setQueryData(["issue", issue.id], latest);
  }
  return (
    <form onSubmit={submit}>
      {!issue && !parent && (
        <Field label="任务类型">
          <select
            value={kind}
            onChange={(event) => setKind(event.target.value as Issue["kind"])}
          >
            <option value="DEVELOPMENT">开发任务 · 独立分支与交付</option>
            <option value="COORDINATION">
              协调任务 · 跨项目需求对齐与整体验收
            </option>
          </select>
        </Field>
      )}
      {parent && (
        <p className="muted">
          父任务：{project.projectKey}-{parent.number} {parent.title}
        </p>
      )}
      <Field label="任务标题">
        <input
          name="title"
          defaultValue={issue?.title}
          maxLength={200}
          required
          autoFocus
          placeholder="需要一起完成什么？"
        />
      </Field>
      <div className="form-grid">
        <Field label="状态">
          <select name="status" defaultValue={issue?.status ?? initialStatus}>
            {Object.entries(statuses).map(([value, label]) => (
              <option key={value} value={value}>
                {label}
              </option>
            ))}
          </select>
        </Field>
        <Field label="负责人" hint={assignmentHint}>
          <select
            name="assigneeId"
            key={initialAssigneeId ? String(members.isSuccess) : "assignee"}
            defaultValue={issue?.assigneeId ?? initialAssigneeId ?? ""}
            disabled={
              !canAssign ||
              members.isPending ||
              !!members.error ||
              (needsMembership && !membership.data)
            }
          >
            <option value="">暂不指定</option>
            {issue?.assigneeId &&
              !availableAssignees?.some(
                (member) => member.id === issue.assigneeId,
              ) && (
                <option value={issue.assigneeId} disabled>
                  已离开成员（请转交）
                </option>
              )}
            {availableAssignees?.map((member) => (
              <option key={member.id} value={member.id}>
                {member.displayName}
              </option>
            ))}
          </select>
        </Field>
      </div>
      <Field label="任务描述">
        <textarea
          name="description"
          rows={4}
          maxLength={20000}
          defaultValue={issue?.description}
          placeholder="目标、范围、设计约定和必要背景…"
        />
      </Field>
      <Field label="验收标准">
        <textarea
          name="acceptance"
          rows={3}
          maxLength={10000}
          defaultValue={issue?.acceptance}
          placeholder="怎样才算完成？"
        />
      </Field>
      {kind === "DEVELOPMENT" && (
        <Field
          label="开发分支"
          hint={
            managedBranch
              ? "已关联任务分支，不能通过编辑任务更名。"
              : issue
                ? "分支名称必须保留；留空时保留当前分支。"
                : `每个任务必须有分支名称，留空自动生成 issue/${project.projectKey}-任务编号。${autoCreate ? `基于 ${connection.data?.defaultBranch} 创建远程分支。` : "当前仅保存名称，远程分支创建遵循项目配置。"}`
          }
        >
          <input
            name="branch"
            defaultValue={issue?.branch}
            readOnly={managedBranch}
            maxLength={200}
            placeholder={
              issue
                ? "feature/your-task"
                : `留空自动生成 issue/${project.projectKey}-任务编号`
            }
          />
        </Field>
      )}
      {kind === "COORDINATION" && (
        <p className="muted">
          协调任务不创建代码分支。创建后由人邀请各项目负责人，共同确认方案并汇总交付。
        </p>
      )}
      {!issue &&
        kind === "DEVELOPMENT" &&
        connection.data &&
        !connection.data.connected && (
          <p className="muted">
            {project.role === "ADMIN" ? (
              <Link
                to={`/workspaces/${project.workspaceId}/projects/${project.id}/settings`}
              >
                前往项目设置绑定 GitHub 仓库
              </Link>
            ) : (
              "项目尚未绑定 GitHub 仓库，请联系项目管理员。"
            )}
          </p>
        )}
      <ErrorNotice
        error={
          members.error ||
          membership.error ||
          connection.error ||
          branch.error ||
          action.error
        }
      />
      {action.error instanceof ApiError &&
        action.error.status === 409 &&
        issue && (
          <button
            type="button"
            onClick={() => setConfirmRetry(true)}
            disabled={action.pending}
          >
            确认协作变更后，使用最新版本重试
          </button>
        )}
      <div className="form-actions">
        <Submit
          pending={
            action.pending ||
            members.isPending ||
            !!members.error ||
            (!issue &&
              kind === "DEVELOPMENT" &&
              (connection.isPending || !!connection.error)) ||
            (needsMembership && (!membership.data || !!membership.error))
          }
        >
          {issue ? "保存任务" : parent ? "创建子任务" : "创建任务"}
        </Submit>
      </div>
      {confirmRetry && (
        <ConfirmDialog
          title="使用最新任务版本"
          confirmLabel="保留内容并更新版本"
          description="将保留当前填写内容并读取最新任务版本。这不会合并他人的修改，再次保存可能覆盖这些修改，请先与协作成员确认。"
          onConfirm={refreshVersion}
          onClose={() => setConfirmRetry(false)}
        />
      )}
    </form>
  );
}
