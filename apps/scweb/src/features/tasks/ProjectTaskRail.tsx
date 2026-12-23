import { useId, useState } from "react";
import { Link, useMatch } from "react-router-dom";
import { ChevronDown, ChevronRight, Circle } from "lucide-react";
import { statuses } from "../../shared/types";
import type { Issue, Project } from "../../shared/types";
import { ErrorNotice } from "../../shared/ui";
import { SkeletonLine } from "../../shared/LoadingSkeleton";
import { useIssues } from "./hooks";
import { useTaskUnread } from "../notifications/hooks";

export function ProjectTaskRail({
  project,
  onNavigate,
}: {
  project: Project;
  onNavigate?: () => void;
}) {
  const issueId = useMatch(
    "/workspaces/:workspaceId/projects/:projectId/issues/:issueId",
  )?.params.issueId;
  const railId = useId();
  const issues = useIssues(project.id);
  const unread = useTaskUnread(project.id);
  const [expanded, setExpanded] = useState<Record<string, boolean>>({});
  const visible = issues.error ? [] : (issues.data ?? []);
  const roots = visible.filter((issue) => !issue.parentId);
  const base = `/workspaces/${project.workspaceId}/projects/${project.id}`;
  function taskLink(issue: Issue, child = false) {
    const count =
      unread.data?.find((item) => item.issueId === issue.id)?.unreadCount ?? 0;
    return (
      <Link
        className={`task-tree-link${issue.id === issueId ? " is-selected" : ""}${child ? " is-child" : ""}`}
        to={`${base}/issues/${issue.id}`}
        onClick={onNavigate}
        aria-current={issue.id === issueId ? "page" : undefined}
        title={`${project.projectKey}-${issue.number} · ${issue.title} · ${statuses[issue.status]}`}
      >
        <Circle
          size={13}
          className={`task-tree-status status-${issue.status}`}
          aria-label={statuses[issue.status]}
        />
        <span>{issue.title}</span>
        {count > 0 && (
          <i className="task-tree-unread" aria-label={`${count} 条未读消息`} />
        )}
      </Link>
    );
  }
  return (
    <section className="compact-task-tree" aria-label={`${project.name}的任务`}>
      <ErrorNotice error={issues.error} />
      {issues.isPending ? (
        <div
          className="task-tree-loading loading-reveal"
          role="status"
          aria-label="正在加载项目任务"
        >
          <SkeletonLine width="65%" />
        </div>
      ) : (
        roots.map((root) => {
          const children = visible.filter(
            (child) => child.parentId === root.id,
          );
          const open =
            expanded[root.id] ?? children.some((child) => child.id === issueId);
          return (
            <div className="compact-task-group" key={root.id}>
              <div className="compact-task-root">
                {children.length > 0 ? (
                  <button
                    className="icon compact-task-fold"
                    aria-label={`${open ? "收起" : "展开"}${root.title}的子任务`}
                    aria-expanded={open}
                    aria-controls={`${railId}-${root.id}`}
                    onClick={() =>
                      setExpanded((previous) => ({
                        ...previous,
                        [root.id]: !open,
                      }))
                    }
                  >
                    {open ? (
                      <ChevronDown size={13} />
                    ) : (
                      <ChevronRight size={13} />
                    )}
                  </button>
                ) : (
                  <span className="compact-task-spacer" />
                )}
                {taskLink(root)}
              </div>
              {children.length > 0 && (
                <div
                  className="compact-task-children"
                  id={`${railId}-${root.id}`}
                  hidden={!open}
                >
                  {children.map((child) => (
                    <div key={child.id}>{taskLink(child, true)}</div>
                  ))}
                </div>
              )}
            </div>
          );
        })
      )}
      {!issues.isPending && !issues.error && !roots.length && (
        <p className="workbench-navigation-empty">还没有可见任务</p>
      )}
    </section>
  );
}
