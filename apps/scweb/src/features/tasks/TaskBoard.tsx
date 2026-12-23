import { Link } from "react-router-dom";
import { GitBranch, GitMerge, ListTodo, Plus } from "lucide-react";
import { statuses } from "../../shared/types";
import type { Issue, Member, Project, Status } from "../../shared/types";
import { Avatar } from "../../shared/ui";
import { SkeletonLine } from "../../shared/LoadingSkeleton";
import { formatDate } from "../../shared/date";
import { taskStatusIcons } from "./task-status";

export function TaskBoard({
  project,
  issues,
  family,
  members,
  pending,
  membersPending,
  status,
  assignedTo,
  onCreate,
}: {
  project: Project;
  issues: Issue[];
  family: Issue[];
  members: Member[];
  pending: boolean;
  membersPending: boolean;
  status: string;
  assignedTo?: string;
  onCreate: (status: Status) => void;
}) {
  const columns = (Object.keys(statuses) as Status[]).filter(
    (value) => !status || value === status,
  );
  return (
    <section className="task-board" aria-label="项目任务看板" tabIndex={0}>
      {columns.map((column) => {
        const cards = issues.filter((issue) => issue.status === column);
        const StatusIcon = taskStatusIcons[column];
        return (
          <section
            className={`task-board-column board-status-${column}`}
            key={column}
            aria-label={`${statuses[column]}任务`}
          >
            <header className="task-board-column-heading">
              <StatusIcon size={16} />
              <h2>{statuses[column]}</h2>
              <span aria-label={`${pending ? "加载中" : cards.length} 个任务`}>
                {pending ? "—" : cards.length}
              </span>
              <button
                type="button"
                className="icon"
                aria-label={`创建${statuses[column]}任务`}
                title="创建任务"
                onClick={() => onCreate(column)}
              >
                <Plus size={17} />
              </button>
            </header>
            <div className="task-board-cards">
              {pending ? (
                <div
                  className="loading-reveal"
                  role="status"
                  aria-label="正在加载任务"
                >
                  {[0, 1].map((index) => (
                    <div
                      className="task-board-card task-board-card-skeleton"
                      key={index}
                    >
                      <SkeletonLine width="28%" />
                      <SkeletonLine width="85%" />
                      <SkeletonLine width="56%" />
                    </div>
                  ))}
                </div>
              ) : cards.length ? (
                cards.map((issue) => (
                  <TaskBoardCard
                    key={issue.id}
                    issue={issue}
                    project={project}
                    family={family}
                    members={members}
                    membersPending={membersPending}
                    parentContext={
                      !!assignedTo && issue.assigneeId !== assignedTo
                    }
                  />
                ))
              ) : (
                <p className="task-board-empty">暂无任务</p>
              )}
            </div>
          </section>
        );
      })}
    </section>
  );
}

function TaskBoardCard({
  issue,
  project,
  family,
  members,
  membersPending,
  parentContext,
}: {
  issue: Issue;
  project: Project;
  family: Issue[];
  members: Member[];
  membersPending: boolean;
  parentContext: boolean;
}) {
  const owner = members.find((member) => member.id === issue.assigneeId);
  const parent = family.find((current) => current.id === issue.parentId);
  const children = family.filter((current) => current.parentId === issue.id);
  return (
    <Link
      className="task-board-card"
      to={`/workspaces/${project.workspaceId}/projects/${project.id}/issues/${issue.id}`}
      aria-label={`${project.projectKey}-${issue.number} ${issue.title}`}
    >
      <span className="task-board-card-key">
        {project.projectKey}-{issue.number}
        {parentContext && (
          <span className="task-board-context-label">父任务上下文</span>
        )}
      </span>
      <h3>{issue.title}</h3>
      {(parent || children.length > 0 || issue.branch) && (
        <div className="task-board-card-context">
          {parent && (
            <span title={`父任务：${parent.title}`}>
              <GitMerge size={12} />
              子任务 · {project.projectKey}-{parent.number}
            </span>
          )}
          {children.length > 0 && (
            <span>
              <ListTodo size={12} />
              {children.filter((child) => child.status === "DONE").length}/
              {children.length} 子任务
            </span>
          )}
          {issue.branch && (
            <span title={issue.branch}>
              <GitBranch size={12} />
              {issue.branch}
            </span>
          )}
        </div>
      )}
      <footer>
        <span className="task-board-owner">
          {owner ? (
            <>
              <Avatar name={owner.displayName} />
              <span>{owner.displayName}</span>
            </>
          ) : membersPending && issue.assigneeId ? (
            <SkeletonLine width={48} />
          ) : (
            <span className="muted">
              {issue.assigneeId ? "已离开成员" : "未分配"}
            </span>
          )}
        </span>
        <time
          dateTime={issue.updatedAt}
          title={`更新于 ${formatDate(issue.updatedAt)}`}
        >
          {formatDate(issue.updatedAt)}
        </time>
      </footer>
    </Link>
  );
}
