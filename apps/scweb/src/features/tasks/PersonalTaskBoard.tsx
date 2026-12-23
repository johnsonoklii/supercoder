import { Link } from "react-router-dom";
import { useInfiniteQuery } from "@tanstack/react-query";
import { GitMerge, Plus } from "lucide-react";
import { statuses } from "../../shared/types";
import type { Status } from "../../shared/types";
import { Avatar, ErrorNotice } from "../../shared/ui";
import { SkeletonLine } from "../../shared/LoadingSkeleton";
import { formatDate } from "../../shared/date";
import {
  personalTaskColumns,
  personalTaskQueryOptions,
} from "./personal-task-queries";
import type {
  PersonalTask,
  PersonalTaskStatus,
  PersonalTaskView,
} from "./personal-task-queries";
import { taskStatusIcons } from "./task-status";
import "./task-board.css";

interface BoardProps {
  workspaceId: string;
  view: PersonalTaskView;
  status: PersonalTaskStatus;
  projectId: string;
  search: string;
  canCreate: boolean;
  onCreate: (status: Status) => void;
}

export function PersonalTaskBoard(props: BoardProps) {
  return (
    <section
      className="task-board personal-task-board"
      aria-label={`${props.view === "assigned" ? "我负责的" : "我参与的"}任务看板`}
      tabIndex={0}
    >
      {personalTaskColumns(props.status).map((column) => (
        <PersonalTaskColumn key={column} {...props} column={column} />
      ))}
    </section>
  );
}

function PersonalTaskColumn({
  workspaceId,
  view,
  status,
  projectId,
  search,
  canCreate,
  onCreate,
  column,
}: BoardProps & { column: Status }) {
  const excluded = status === "ACTIVE" && column === "DONE";
  const tasks = useInfiniteQuery({
    ...personalTaskQueryOptions(workspaceId, view, column, projectId, search),
    enabled: !excluded,
  });
  const rows =
    excluded || tasks.isError
      ? []
      : [
          ...new Map(
            (tasks.data?.pages.flatMap((page) => page.items) ?? []).map(
              (task) => [task.id, task],
            ),
          ).values(),
        ];
  const pending = !excluded && tasks.isPending;
  const StatusIcon = taskStatusIcons[column];
  const count =
    pending || (!excluded && tasks.isError)
      ? "—"
      : `${rows.length}${!excluded && tasks.hasNextPage ? "+" : ""}`;

  return (
    <section
      className={`task-board-column board-status-${column}`}
      aria-label={`${statuses[column]}任务`}
    >
      <header className="task-board-column-heading">
        <StatusIcon size={16} />
        <h2>{statuses[column]}</h2>
        <span aria-label={`${count} 个任务`}>{count}</span>
        <button
          className="icon"
          aria-label={`创建${statuses[column]}任务`}
          title={canCreate ? "创建任务" : "请先加入或创建项目"}
          disabled={!canCreate}
          onClick={() => onCreate(column)}
        >
          <Plus size={17} />
        </button>
      </header>
      <div className="task-board-cards">
        {!excluded && tasks.isError ? (
          <div className="personal-board-error">
            <ErrorNotice error={tasks.error} />
            <button onClick={() => void tasks.refetch()}>重新加载任务</button>
          </div>
        ) : pending ? (
          <div
            className="loading-reveal"
            role="status"
            aria-label={`正在加载${statuses[column]}任务`}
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
        ) : rows.length ? (
          rows.map((task) => (
            <PersonalTaskCard
              key={task.id}
              workspaceId={workspaceId}
              task={task}
            />
          ))
        ) : (
          <p className="task-board-empty">暂无任务</p>
        )}
        {!excluded && !tasks.isError && tasks.hasNextPage && (
          <button
            className="personal-board-more"
            disabled={tasks.isFetchingNextPage}
            onClick={() => void tasks.fetchNextPage()}
          >
            {tasks.isFetchingNextPage
              ? "正在加载…"
              : `加载更多${statuses[column]}任务`}
          </button>
        )}
      </div>
    </section>
  );
}

function PersonalTaskCard({
  workspaceId,
  task,
}: {
  workspaceId: string;
  task: PersonalTask;
}) {
  return (
    <Link
      className="task-board-card"
      to={`/workspaces/${workspaceId}/projects/${task.projectId}/issues/${task.id}`}
      aria-label={`${task.projectKey}-${task.number} ${task.title}`}
    >
      <span className="task-board-card-key">
        {task.projectKey}-{task.number}
        <span className="personal-board-project" title={task.projectName}>
          {task.projectName}
        </span>
      </span>
      <h3>{task.title}</h3>
      {task.parentId && (
        <div className="task-board-card-context">
          <span title={`父任务：${task.parentTitle}`}>
            <GitMerge size={12} />
            子任务 · {task.projectKey}-{task.parentNumber}
          </span>
        </div>
      )}
      <footer>
        <span className="task-board-owner">
          {task.assigneeName ? (
            <>
              <Avatar name={task.assigneeName} />
              <span>{task.assigneeName}</span>
            </>
          ) : (
            <span className="muted">
              {task.assigneeId ? "已离开成员" : "未分配"}
            </span>
          )}
        </span>
        <time
          dateTime={task.updatedAt}
          title={`更新于 ${formatDate(task.updatedAt)}`}
        >
          {formatDate(task.updatedAt)}
        </time>
      </footer>
    </Link>
  );
}
