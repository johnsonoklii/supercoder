import { useState } from "react";
import { Link } from "react-router-dom";
import { useQuery, useQueryClient } from "@tanstack/react-query";
import { ChevronDown, ChevronRight, Circle } from "lucide-react";
import { api } from "../../shared/api";
import { statuses } from "../../shared/types";
import type { Issue, Member, Project, TaskScope } from "../../shared/types";
import { useProfile } from "../../shared/session";
import { Avatar, Empty, ErrorNotice } from "../../shared/ui";
import {
  PageSkeleton,
  SkeletonLine,
  TaskRowsSkeleton,
} from "../../shared/LoadingSkeleton";
import { useProject } from "../workspaces/hooks";
import { useIssues } from "./hooks";
import { useTaskNavigation } from "./taskNavigation";
import { TaskBoard } from "./TaskBoard";
import { TaskToolbar } from "./TaskToolbar";
import { issueListQueryOptions } from "./queries";
import { usePreparedValue } from "../../shared/usePreparedValue";
import "./task-board.css";

export function StatusBadge({ status }: { status: Issue["status"] }) {
  return (
    <span className={`status status-${status}`}>
      <Circle size={11} />
      {statuses[status]}
    </span>
  );
}

export function TasksPage() {
  const project = useProject();
  if (project.isPending) return <PageSkeleton tasks />;
  if (!project.data) return <ErrorNotice error={project.error} />;
  return <TaskList key={project.data.id} project={project.data} />;
}

function TaskList({ project }: { project: Project }) {
  const { createTask } = useTaskNavigation();
  const profile = useProfile();
  const client = useQueryClient();
  const defaultScope = project.role === "ADMIN" ? "ALL" : "PARTICIPATING";
  const selection = usePreparedValue<TaskScope>(defaultScope, (next) =>
    client.prefetchQuery(
      issueListQueryOptions(
        project.id,
        next === defaultScope ? undefined : next,
      ),
    ),
  );
  const scope = selection.value;
  const effectiveScope =
    scope === "ALL" && project.role !== "ADMIN" ? "PARTICIPATING" : scope;
  const issues = useIssues(
    project.id,
    effectiveScope === defaultScope ? undefined : effectiveScope,
  );
  const projectIssues = useIssues(project.id);
  const [search, setSearch] = useState("");
  const [status, setStatus] = useState("");
  const [view, setView] = useState<"board" | "list">("board");
  const [folded, setFolded] = useState<Set<string>>(new Set());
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
  const all = issues.data ?? [];
  const family = projectIssues.error ? [] : (projectIssues.data ?? all);
  const matches = (issue: Issue) =>
    `${project.projectKey}-${issue.number} ${issue.title}`
      .toLowerCase()
      .includes(search.toLowerCase()) &&
    (!status || issue.status === status);
  const roots = all.filter(
    (issue) =>
      !issue.parentId &&
      (matches(issue) ||
        all.some((child) => child.parentId === issue.id && matches(child))),
  );
  function toggle(id: string) {
    setFolded((previous) => {
      const next = new Set(previous);
      if (next.has(id)) next.delete(id);
      else next.add(id);
      return next;
    });
  }
  const base = `/workspaces/${project.workspaceId}/projects/${project.id}`;
  function row(issue: Issue, child = false) {
    const children = family.filter((current) => current.parentId === issue.id);
    const owner = members.data?.find(
      (member) => member.id === issue.assigneeId,
    );
    return (
      <div
        className={`task-row project-task-row ${child ? "child-row" : ""}`}
        key={issue.id}
      >
        <div className="task-title-cell project-task-title-cell">
          {children.length > 0 ? (
            <button
              className="icon"
              aria-label={`${folded.has(issue.id) ? "展开" : "收起"}子任务`}
              aria-expanded={!folded.has(issue.id)}
              onClick={() => toggle(issue.id)}
            >
              {folded.has(issue.id) ? (
                <ChevronRight size={17} />
              ) : (
                <ChevronDown size={17} />
              )}
            </button>
          ) : null}
          <div className="project-task-title">
            <span className="code">
              {child ? "↳ " : ""}
              {project.projectKey}-{issue.number}
              {child
                ? ` · 子任务 / ${project.projectKey}-${family.find((parent) => parent.id === issue.parentId)?.number ?? "…"}`
                : children.length > 0
                  ? " · 父任务"
                  : ""}
            </span>
            <Link to={`${base}/issues/${issue.id}`}>{issue.title}</Link>
          </div>
          {effectiveScope === "ASSIGNED" && issue.assigneeId !== profile.id && (
            <span className="badge">父任务上下文</span>
          )}
        </div>
        <StatusBadge status={issue.status} />
        <span className="owner-name project-task-owner">
          {members.isPending && issue.assigneeId ? (
            <SkeletonLine width={46} />
          ) : owner ? (
            <>
              <Avatar name={owner.displayName} />
              <span>{owner.displayName}</span>
            </>
          ) : issue.assigneeId ? (
            "已离开成员"
          ) : (
            "未分配"
          )}
        </span>
        <span className="project-task-delivery">
          {children.length > 0 ? (
            <span>
              {children.filter((current) => current.status === "DONE").length} /{" "}
              {children.length} <span className="muted">已完成</span>
            </span>
          ) : (
            <span className="code">{issue.branch || "—"}</span>
          )}
        </span>
      </div>
    );
  }
  return (
    <div
      className={`page project-tasks-page task-overview-page${view === "board" ? " task-board-page" : ""}`}
    >
      <TaskToolbar
        project={project}
        scope={
          selection.requested === "ALL" && project.role !== "ADMIN"
            ? "PARTICIPATING"
            : selection.requested
        }
        onScope={(next) => void selection.select(next)}
        status={status}
        onStatus={setStatus}
        search={search}
        onSearch={setSearch}
        view={view}
        onView={setView}
        onCreate={() => createTask()}
      />
      <ErrorNotice error={issues.error || members.error} />
      {selection.pending && (
        <div
          className="navigation-progress"
          role="status"
          aria-label="正在更新任务范围"
        >
          <span />
        </div>
      )}
      <div
        className="task-overview-body"
        aria-busy={selection.pending}
        inert={selection.pending}
      >
        {issues.error ? null : view === "board" ? (
          <TaskBoard
            project={project}
            issues={all.filter(matches)}
            family={family}
            members={members.data ?? []}
            pending={issues.isPending}
            membersPending={members.isPending}
            status={status}
            assignedTo={effectiveScope === "ASSIGNED" ? profile.id : undefined}
            onCreate={createTask}
          />
        ) : issues.isPending || roots.length ? (
          <section
            className="task-table project-task-table"
            aria-label="项目任务列表"
          >
            <div className="task-row project-task-row table-head">
              <span>任务</span>
              <span>状态</span>
              <span>负责人</span>
              <span>分支 / 子任务进度</span>
            </div>
            {issues.isPending ? (
              <TaskRowsSkeleton />
            ) : (
              roots.map((root) => (
                <div className="task-tree" key={root.id}>
                  {row(root)}
                  {(!folded.has(root.id) || !!search || !!status) &&
                    all
                      .filter(
                        (child) =>
                          child.parentId === root.id &&
                          (matches(child) || (!search && !status)),
                      )
                      .map((child) => row(child, true))}
                </div>
              ))
            )}
          </section>
        ) : (
          <Empty
            title={
              all.length
                ? "没有匹配的任务"
                : effectiveScope === "ASSIGNED"
                  ? "还没有你负责的任务"
                  : effectiveScope === "PARTICIPATING"
                    ? "还没有参与的任务"
                    : "让目标成为一个任务"
            }
          >
            <p className="muted">
              {effectiveScope === "ASSIGNED"
                ? "这里展示你负责的任务，以及关联的父任务上下文。"
                : "创建任务，或由负责人将你添加为任务成员，即可参与讨论和开发。"}
            </p>
            <button onClick={() => createTask()}>创建任务</button>
          </Empty>
        )}
      </div>
    </div>
  );
}
