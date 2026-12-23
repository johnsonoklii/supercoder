import { Discussion } from "./Discussion";
import { AcceptForm } from "./AcceptForm";
import { useState } from "react";
import { Link, Navigate, useNavigate, useParams } from "react-router-dom";
import { useQuery, useQueryClient } from "@tanstack/react-query";
import {
  ArrowLeft,
  Pencil,
  Plus,
  MessageSquare,
  FileText,
  History,
  CheckCheck,
  Archive,
  PanelRightClose,
  PanelRightOpen,
} from "lucide-react";
import { useProfile } from "../../shared/session";
import { api } from "../../shared/api";
import type { Issue, Project } from "../../shared/types";
import { Avatar, ErrorNotice, Loading, Modal } from "../../shared/ui";
import { formatDate } from "../../shared/date";
import { ConfirmDialog } from "../../shared/ConfirmDialog";
import { useProject } from "../workspaces/hooks";
import { IssueForm } from "./IssueForm";
import { StatusBadge } from "./TasksPage";
import { useIssues, useTaskMembership } from "./hooks";
import { TaskMembers } from "./TaskMembers";
import { discussionQueryOptions, issueQueryOptions } from "./queries";
import { activityQueryOptions } from "../activity/queries";
import { usePreparedValue } from "../../shared/usePreparedValue";
import { TaskRailToggle } from "./TaskRailToggle";
import { ActivityFeed } from "../activity/ActivityFeed";
import { TaskGitBranch } from "../git/TaskGitBranch";
import { TaskCoordination } from "../coordination/TaskCoordination";

export function TaskPage() {
  const { issueId } = useParams();
  const project = useProject();
  const issue = useQuery(issueQueryOptions(issueId));
  if (project.isPending || issue.isPending) return <Loading />;
  if (project.error || issue.error || !project.data || !issue.data)
    return <ErrorNotice error={project.error || issue.error} />;
  if (issue.data.projectId !== project.data.id)
    return <ErrorNotice error={new Error("任务不属于当前项目")} />;
  if (issue.data.kind === "COORDINATION")
    return (
      <Navigate
        to={`/workspaces/${project.data.workspaceId}/coordination/${issue.data.id}`}
        replace
      />
    );
  return (
    <TaskRoom key={issue.data.id} project={project.data} issue={issue.data} />
  );
}

function TaskRoom({ project, issue }: { project: Project; issue: Issue }) {
  const profile = useProfile();
  const client = useQueryClient();
  const navigate = useNavigate();
  const issues = useIssues(project.id);
  const [modal, setModal] = useState<
    "edit" | "child" | "accept" | "archive" | null
  >(null);
  const tabSelection = usePreparedValue<"discussion" | "details" | "activity">(
    "discussion",
    (next) =>
      next === "activity"
        ? client.prefetchInfiniteQuery(activityQueryOptions("issues", issue.id))
        : next === "discussion"
          ? client.prefetchInfiniteQuery(discussionQueryOptions(issue.id))
          : Promise.resolve(),
  );
  const tab = tabSelection.value;
  const [contextHidden, setContextHidden] = useState(false);
  const membership = useTaskMembership(issue.id);
  const owner = membership.data?.members.find(
    (member) => member.id === issue.assigneeId,
  );
  const children =
    issues.data?.filter((child) => child.parentId === issue.id) ?? [];
  const parent = issues.data?.find((current) => current.id === issue.parentId);
  const canAccept =
    children.length > 0 &&
    issue.status !== "DONE" &&
    (profile.id === issue.assigneeId || project.role === "ADMIN");
  const base = `/workspaces/${project.workspaceId}/projects/${project.id}`;
  async function archive(reason: string) {
    await api(
      `/issues/${issue.id}?version=${issue.version}&reason=${encodeURIComponent(reason)}`,
      "DELETE",
    );
    await client.invalidateQueries({ queryKey: ["issues", project.id] });
    await client.invalidateQueries({ queryKey: ["personal-tasks"] });
    navigate(`${base}/tasks`);
  }
  return (
    <div className={`task-room${contextHidden ? " context-collapsed" : ""}`}>
      <section className="conversation">
        <header className="room-heading">
          <TaskRailToggle />
          <Link
            className="room-back"
            to={`${base}/tasks`}
            aria-label="返回项目任务"
          >
            <ArrowLeft size={17} />
          </Link>
          <h1>{issue.title}</h1>
          <span className="code room-issue-key">
            {project.projectKey}-{issue.number}
          </span>
          <nav className="room-tabs" aria-label="任务内容">
            <button
              className={
                tabSelection.requested === "discussion" ? "active" : ""
              }
              aria-label="任务群聊"
              title="任务群聊"
              aria-pressed={tabSelection.requested === "discussion"}
              onClick={() => void tabSelection.select("discussion")}
            >
              <MessageSquare size={16} />
              <span>任务群聊</span>
            </button>
            <button
              className={tabSelection.requested === "details" ? "active" : ""}
              aria-label="任务说明"
              title="任务说明"
              aria-pressed={tabSelection.requested === "details"}
              onClick={() => void tabSelection.select("details")}
            >
              <FileText size={16} />
              <span>任务说明</span>
            </button>
            <button
              className={tabSelection.requested === "activity" ? "active" : ""}
              aria-label="活动记录"
              title="活动记录"
              aria-pressed={tabSelection.requested === "activity"}
              onClick={() => void tabSelection.select("activity")}
            >
              <History size={16} />
              <span>活动记录</span>
            </button>
          </nav>
          <button
            title="编辑任务"
            aria-label="编辑任务"
            className="icon"
            onClick={() => setModal("edit")}
          >
            <Pencil size={17} />
          </button>
          <button
            className="icon"
            onClick={() => setContextHidden((previous) => !previous)}
            aria-label={contextHidden ? "展开任务属性" : "收起任务属性"}
            title={contextHidden ? "展开任务属性" : "收起任务属性"}
            aria-expanded={!contextHidden}
          >
            {contextHidden ? (
              <PanelRightOpen size={18} />
            ) : (
              <PanelRightClose size={18} />
            )}
          </button>
        </header>
        {tabSelection.pending && (
          <div
            className="navigation-progress"
            role="status"
            aria-label="正在切换任务内容"
          >
            <span />
          </div>
        )}
        {tab === "discussion" ? (
          <Discussion issueId={issue.id} />
        ) : tab === "activity" ? (
          <ActivityFeed kind="issues" id={issue.id} />
        ) : (
          <div className="task-description">
            <h2>任务描述</h2>
            <p>{issue.description || "还没有任务描述。"}</p>
            <h2>验收标准</h2>
            <p>{issue.acceptance || "还没有填写验收标准。"}</p>
            {issue.acceptanceNote && (
              <>
                <h2>验收记录</h2>
                <p>{issue.acceptanceNote}</p>
                <small>
                  {issue.acceptedAt && formatDate(issue.acceptedAt)}
                </small>
              </>
            )}
          </div>
        )}
      </section>
      <aside className="context-panel">
        <header>
          <h2>任务属性</h2>
          <StatusBadge status={issue.status} />
        </header>
        <section className="context-goal">
          <h3>目标与验收</h3>
          <p>
            {issue.acceptance ||
              issue.description ||
              "在任务说明中补充目标与验收标准。"}
          </p>
        </section>
        <dl>
          <dt>负责人</dt>
          <dd>
            {owner ? (
              <span className="person">
                <Avatar name={owner.displayName} />
                {owner.displayName}
              </span>
            ) : issue.assigneeId ? (
              "已离开成员"
            ) : (
              "未分配"
            )}
          </dd>
          <dt>最后更新</dt>
          <dd>{formatDate(issue.updatedAt)}</dd>
        </dl>
        <TaskGitBranch issue={issue} project={project} />
        <TaskCoordination issueId={issue.id} />
        {parent && (
          <section className="context-section">
            <h3>父任务</h3>
            <Link className="context-task" to={`${base}/issues/${parent.id}`}>
              <span className="code">
                {project.projectKey}-{parent.number}
              </span>
              <strong>{parent.title}</strong>
            </Link>
          </section>
        )}
        {!issue.parentId &&
          membership.data &&
          !membership.data.coordinationLocked && (
            <section className="context-section">
              <details>
                <summary>
                  子任务{" "}
                  <span className="badge">
                    {children.filter((child) => child.status === "DONE").length}
                    /{children.length}
                  </span>
                </summary>
                <div className="subtask-list">
                  {children.map((child) => (
                    <Link
                      className="context-task"
                      key={child.id}
                      to={`${base}/issues/${child.id}`}
                    >
                      <span className="code">
                        {project.projectKey}-{child.number}
                      </span>
                      <strong>{child.title}</strong>
                      <StatusBadge status={child.status} />
                    </Link>
                  ))}
                  {children.length === 0 && (
                    <p className="muted">还没有子任务</p>
                  )}
                </div>
              </details>
              {issue.status !== "DONE" && (
                <button
                  className="text-button"
                  onClick={() => setModal("child")}
                >
                  <Plus size={15} />
                  添加子任务
                </button>
              )}
              {canAccept && (
                <button
                  className="primary accept-button"
                  onClick={() => setModal("accept")}
                >
                  <CheckCheck size={17} />
                  验收完成
                </button>
              )}
            </section>
          )}
        <TaskMembers
          key={membership.data?.rootIssueId ?? issue.id}
          issue={issue}
          membership={membership.data}
          base={base}
        />
        <div className="context-bottom">
          <ErrorNotice error={membership.error || issues.error} />
          {membership.data &&
            !membership.data.coordinationLocked &&
            (issue.createdBy === profile.id || project.role === "ADMIN") && (
              <button
                className="text-button danger"
                onClick={() => setModal("archive")}
              >
                <Archive size={15} />
                归档任务
              </button>
            )}
        </div>
      </aside>
      {modal === "edit" && (
        <Modal title="编辑任务" onClose={() => setModal(null)}>
          <IssueForm
            project={project}
            issue={issue}
            onDone={() => setModal(null)}
          />
        </Modal>
      )}
      {modal === "archive" && (
        <ConfirmDialog
          title="归档任务"
          confirmLabel="确认归档"
          danger
          description={`归档「${issue.title}」后，任务将从列表隐藏，讨论和活动记录保留。项目管理员可在已归档任务中恢复。`}
          reason={{
            required: !!issue.parentId && issue.status !== "DONE",
            hint:
              issue.parentId && issue.status !== "DONE"
                ? "未完成子任务归档须填写原因，由父任务负责人或项目管理员确认。"
                : undefined,
          }}
          onConfirm={archive}
          onClose={() => setModal(null)}
        />
      )}
      {modal === "child" && (
        <Modal title="创建子任务" onClose={() => setModal(null)}>
          <IssueForm
            project={project}
            parent={issue}
            onDone={() => setModal(null)}
          />
        </Modal>
      )}
      {modal === "accept" && (
        <Modal title="验收父任务" onClose={() => setModal(null)}>
          <AcceptForm
            issue={issue}
            allDone={children.every((child) => child.status === "DONE")}
            onDone={() => setModal(null)}
          />
        </Modal>
      )}
    </div>
  );
}
