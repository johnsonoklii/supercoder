import { useEffect, useRef, useState } from "react";
import type { ReactNode } from "react";
import { Link } from "react-router-dom";
import {
  Archive,
  Columns3,
  List,
  MoreHorizontal,
  PanelLeftOpen,
  Plus,
  Search,
  SlidersHorizontal,
} from "lucide-react";
import { statuses } from "../../shared/types";
import type { Project, TaskScope } from "../../shared/types";
import { useWorkspaceNavigation } from "../workspaces/navigation";
import "./task-toolbar.css";

export function TaskToolbar({
  project,
  scope,
  onScope,
  status,
  onStatus,
  search,
  onSearch,
  view,
  onView,
  onCreate,
}: {
  project: Project;
  scope: TaskScope;
  onScope: (scope: TaskScope) => void;
  status: string;
  onStatus: (status: string) => void;
  search: string;
  onSearch: (search: string) => void;
  view: "board" | "list";
  onView: (view: "board" | "list") => void;
  onCreate: () => void;
}) {
  const { toggleNavigation } = useWorkspaceNavigation();
  const archivePath = `/workspaces/${project.workspaceId}/projects/${project.id}/archives`;
  return (
    <header className="task-overview-toolbar" aria-label="任务工具栏">
      <button
        className="icon"
        aria-label="展开侧边导航"
        title="展开或收起侧边导航"
        onClick={toggleNavigation}
      >
        <PanelLeftOpen size={18} />
      </button>
      <h1 title={project.name}>{project.name}</h1>
      <select
        className="task-toolbar-scope"
        aria-label="任务范围"
        value={scope}
        onChange={(event) => onScope(event.target.value as TaskScope)}
      >
        {project.role === "ADMIN" && <option value="ALL">全部任务</option>}
        <option value="PARTICIPATING">我参与的</option>
        <option value="ASSIGNED">我负责的</option>
      </select>
      <div className="task-toolbar-actions">
        <label className="task-toolbar-search">
          <Search size={16} />
          <input
            aria-label="搜索任务"
            placeholder="搜索任务…"
            value={search}
            onChange={(event) => onSearch(event.target.value)}
          />
        </label>
        <ToolbarMenu
          label="筛选任务"
          icon={<SlidersHorizontal size={17} />}
          className="task-filter-menu"
          active={!!status || !!search}
        >
          {() => (
            <>
              <label className="task-toolbar-mobile-search">
                搜索任务
                <input
                  aria-label="筛选中搜索任务"
                  placeholder="标题或编号"
                  value={search}
                  onChange={(event) => onSearch(event.target.value)}
                />
              </label>
              <label className="task-toolbar-filter-field">
                任务状态
                <select
                  aria-label="按状态筛选"
                  value={status}
                  onChange={(event) => onStatus(event.target.value)}
                >
                  <option value="">全部状态</option>
                  {Object.entries(statuses).map(([value, label]) => (
                    <option key={value} value={value}>
                      {label}
                    </option>
                  ))}
                </select>
              </label>
              <button
                type="button"
                className="task-toolbar-clear"
                disabled={!status && !search}
                onClick={() => {
                  onStatus("");
                  onSearch("");
                }}
              >
                清除筛选
              </button>
            </>
          )}
        </ToolbarMenu>
        <div
          className="task-view-switch task-toolbar-view"
          role="group"
          aria-label="任务展示方式"
        >
          <button
            type="button"
            aria-label="看板视图"
            title="看板视图"
            aria-pressed={view === "board"}
            onClick={() => onView("board")}
          >
            <Columns3 size={17} />
          </button>
          <button
            type="button"
            aria-label="列表视图"
            title="列表视图"
            aria-pressed={view === "list"}
            onClick={() => onView("list")}
          >
            <List size={17} />
          </button>
        </div>
        <ToolbarMenu
          label="更多任务操作"
          icon={<MoreHorizontal size={19} />}
          className={project.role === "ADMIN" ? "" : "task-toolbar-member-more"}
        >
          {(close) => (
            <>
              <div
                className="task-toolbar-mobile-views"
                role="group"
                aria-label="切换任务展示方式"
              >
                <button
                  type="button"
                  aria-pressed={view === "board"}
                  onClick={() => {
                    onView("board");
                    close();
                  }}
                >
                  <Columns3 size={16} />
                  看板视图
                </button>
                <button
                  type="button"
                  aria-pressed={view === "list"}
                  onClick={() => {
                    onView("list");
                    close();
                  }}
                >
                  <List size={16} />
                  列表视图
                </button>
              </div>
              {project.role === "ADMIN" && (
                <Link to={archivePath} onClick={close}>
                  <Archive size={16} />
                  已归档任务
                </Link>
              )}
            </>
          )}
        </ToolbarMenu>
        <button
          type="button"
          className="primary task-toolbar-create"
          aria-label="创建任务"
          onClick={onCreate}
        >
          <Plus size={17} />
          <span>创建任务</span>
        </button>
      </div>
    </header>
  );
}

function ToolbarMenu({
  label,
  icon,
  children,
  className = "",
  active = false,
}: {
  label: string;
  icon: ReactNode;
  children: (close: () => void) => ReactNode;
  className?: string;
  active?: boolean;
}) {
  const details = useRef<HTMLDetailsElement>(null);
  const [open, setOpen] = useState(false);
  useEffect(() => {
    function outside(event: PointerEvent) {
      if (
        event.target instanceof Node &&
        !details.current?.contains(event.target)
      )
        setOpen(false);
    }
    function escape(event: KeyboardEvent) {
      if (event.key !== "Escape" || !details.current?.open) return;
      setOpen(false);
      details.current.querySelector("summary")?.focus();
    }
    document.addEventListener("pointerdown", outside);
    document.addEventListener("keydown", escape);
    return () => {
      document.removeEventListener("pointerdown", outside);
      document.removeEventListener("keydown", escape);
    };
  }, []);
  return (
    <details
      className={`task-toolbar-menu ${className}`}
      ref={details}
      open={open}
    >
      <summary
        aria-label={label}
        title={label}
        className={active ? "has-filter" : undefined}
        onClick={(event) => {
          event.preventDefault();
          setOpen((previous) => !previous);
        }}
      >
        {icon}
        {active && <i />}
      </summary>
      <div className="task-toolbar-popover">
        {children(() => setOpen(false))}
      </div>
    </details>
  );
}
