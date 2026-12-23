import type { CSSProperties } from "react";
import "./loading.css";

export function SkeletonLine({
  width = "100%",
  className = "",
}: {
  width?: CSSProperties["width"];
  className?: string;
}) {
  return (
    <span
      aria-hidden="true"
      className={`skeleton-line ${className}`}
      style={{ width }}
    />
  );
}

export function ContentSkeleton() {
  return (
    <div
      className="content-skeleton loading-reveal"
      role="status"
      aria-label="正在加载内容"
      aria-busy="true"
    >
      <SkeletonLine width="42%" />
      <SkeletonLine width="80%" />
      <SkeletonLine width="65%" />
    </div>
  );
}

export function TaskRowsSkeleton() {
  return (
    <div
      className="loading-reveal"
      role="status"
      aria-label="正在加载任务"
      aria-busy="true"
    >
      {[0, 1, 2].map((row) => (
        <div
          className="task-row task-skeleton-row"
          key={row}
          aria-hidden="true"
        >
          <div className="task-skeleton-title">
            <SkeletonLine width={55} />
            <SkeletonLine width={row === 1 ? "48%" : "65%"} />
          </div>
          <SkeletonLine width={65} />
          <SkeletonLine width={46} className="owner-name" />
        </div>
      ))}
    </div>
  );
}

export function PageSkeleton({ tasks = false }: { tasks?: boolean }) {
  return (
    <div
      className="page page-skeleton"
      aria-busy="true"
      aria-label="正在准备页面"
    >
      <div className="page-heading compact" aria-hidden="true">
        <div>
          <SkeletonLine width={85} />
          <SkeletonLine
            width={tasks ? 110 : 150}
            className="skeleton-page-title"
          />
        </div>
        <SkeletonLine width={105} className="skeleton-control" />
      </div>
      {tasks && (
        <div className="task-skeleton-scopes" aria-hidden="true">
          <SkeletonLine width={65} />
          <SkeletonLine width={65} />
          <SkeletonLine width={65} />
        </div>
      )}
      <div className="toolbar" aria-hidden="true">
        <SkeletonLine
          width={330}
          className="skeleton-control skeleton-search"
        />
        <SkeletonLine width={140} className="skeleton-control" />
      </div>
      {tasks ? (
        <div className="task-table">
          <div className="task-row table-head" aria-hidden="true">
            <span>任务 / 子任务</span>
            <span>状态</span>
            <span>负责人</span>
          </div>
          <TaskRowsSkeleton />
        </div>
      ) : (
        <ContentSkeleton />
      )}
    </div>
  );
}

export function WorkspaceSkeleton({ tasks = false }: { tasks?: boolean }) {
  return (
    <div className="app-shell workspace-skeleton">
      <aside
        className="sidebar product-sidebar skeleton-sidebar"
        aria-hidden="true"
      >
        <div className="brand">
          <span className="wordmark">
            supercoder<span>.</span>
          </span>
        </div>
        <div className="skeleton-space">
          <SkeletonLine width={36} className="skeleton-avatar" />
          <SkeletonLine width={86} />
        </div>
        <SkeletonLine className="skeleton-project" />
        <div className="skeleton-navigation">
          {[0, 1, 2, 3, 4].map((item) => (
            <SkeletonLine key={item} width={item === 1 ? "95%" : "68%"} />
          ))}
        </div>
        <div className="skeleton-account">
          <SkeletonLine width={28} className="skeleton-avatar" />
          <SkeletonLine width={90} />
        </div>
      </aside>
      <main className="workspace-main">
        <PageSkeleton tasks={tasks} />
      </main>
    </div>
  );
}
