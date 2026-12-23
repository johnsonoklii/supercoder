import { useId } from "react";
import { NavLink, useMatch } from "react-router-dom";
import { useInfiniteQuery, useQueryClient } from "@tanstack/react-query";
import {
  ChevronDown,
  ChevronRight,
  UserRoundCheck,
  UsersRound,
  LoaderCircle,
} from "lucide-react";
import { ErrorNotice, Loading } from "../../shared/ui";
import { statuses } from "../../shared/types";
import { personalTaskQueryOptions } from "./personal-task-queries";
import type { PersonalTaskView } from "./personal-task-queries";
import { taskStatusIcons } from "./task-status";
import { usePreparedValue } from "../../shared/usePreparedValue";
import "./personal-task-navigation.css";

export function PersonalTaskNavigation({
  workspaceId,
  view,
  onNavigate,
}: {
  workspaceId: string;
  view: PersonalTaskView;
  onNavigate: () => void;
}) {
  const path = `/workspaces/${workspaceId}/tasks/${view}`;
  const active = !!useMatch(path);
  const client = useQueryClient();
  const disclosure = usePreparedValue<boolean | undefined>(undefined, (next) =>
    next
      ? client.prefetchInfiniteQuery(
          personalTaskQueryOptions(workspaceId, view),
        )
      : Promise.resolve(),
  );
  const open = disclosure.value ?? active;
  const expanding = disclosure.pending && disclosure.requested === true;
  const title = view === "assigned" ? "我负责的" : "我参与的";
  const Icon = view === "assigned" ? UserRoundCheck : UsersRound;
  const contentId = useId();

  function expandAndNavigate() {
    void disclosure.select(true);
    onNavigate();
  }

  return (
    <div className="personal-view-group">
      <div className={`personal-view-heading${active ? " is-selected" : ""}`}>
        <button
          className="icon personal-view-toggle"
          aria-label={`${open || expanding ? "收起" : "展开"}${title}任务`}
          aria-expanded={open}
          aria-busy={expanding}
          aria-controls={contentId}
          onClick={() => void disclosure.select(expanding ? false : !open)}
        >
          {expanding ? (
            <LoaderCircle size={14} className="personal-view-loading-icon" />
          ) : open ? (
            <ChevronDown size={14} />
          ) : (
            <ChevronRight size={14} />
          )}
        </button>
        <NavLink to={path} onClick={expandAndNavigate}>
          <Icon size={17} />
          <span>{title}</span>
        </NavLink>
      </div>
      <div id={contentId} hidden={!open}>
        {open && (
          <PersonalTaskLinks
            workspaceId={workspaceId}
            view={view}
            title={title}
            onNavigate={expandAndNavigate}
          />
        )}
      </div>
    </div>
  );
}

function PersonalTaskLinks({
  workspaceId,
  view,
  title,
  onNavigate,
}: {
  workspaceId: string;
  view: PersonalTaskView;
  title: string;
  onNavigate: () => void;
}) {
  const tasks = useInfiniteQuery(personalTaskQueryOptions(workspaceId, view));
  const rows = [
    ...new Map(
      (tasks.data?.pages.flatMap((page) => page.items) ?? []).map((task) => [
        task.id,
        task,
      ]),
    ).values(),
  ];

  return (
    <section className="personal-view-tasks" aria-label={`${title}下拉任务`}>
      <ErrorNotice error={tasks.error} />
      {tasks.isError ? (
        <button className="text-button" onClick={() => void tasks.refetch()}>
          重新加载
        </button>
      ) : tasks.isPending ? (
        <Loading />
      ) : rows.length ? (
        rows.map((task) => {
          const StatusIcon = taskStatusIcons[task.status];
          return (
            <NavLink
              key={task.id}
              className={({ isActive }) =>
                `task-tree-link${isActive ? " is-selected" : ""}`
              }
              to={`/workspaces/${workspaceId}/projects/${task.projectId}/issues/${task.id}`}
              onClick={onNavigate}
              title={`${task.projectName} / ${task.projectKey}-${task.number} · ${task.title} · ${statuses[task.status]}${task.parentId ? ` · 子任务 / ${task.projectKey}-${task.parentNumber}` : ""}`}
            >
              <StatusIcon
                size={13}
                className={`task-tree-status status-${task.status}`}
              />
              <span>{task.title}</span>
              <small>
                {task.projectKey}-{task.number}
              </small>
            </NavLink>
          );
        })
      ) : (
        <p className="workbench-navigation-empty">暂无任务</p>
      )}
      {tasks.hasNextPage && !tasks.isError && (
        <button
          className="text-button personal-view-more"
          disabled={tasks.isFetchingNextPage}
          onClick={() => void tasks.fetchNextPage()}
        >
          {tasks.isFetchingNextPage ? "正在加载…" : "加载更多任务"}
        </button>
      )}
    </section>
  );
}
