import { useEffect, useRef, useState } from "react";
import type { ReactNode } from "react";
import { Link } from "react-router-dom";
import { Check, ChevronDown, Package, Plus, Search } from "lucide-react";
import type { Project, Workspace } from "../../shared/types";

function Switcher({
  label,
  className,
  trigger,
  children,
}: {
  label: string;
  className: string;
  trigger: ReactNode;
  children: (close: () => void) => ReactNode;
}) {
  const ref = useRef<HTMLDetailsElement>(null);
  const [open, setOpen] = useState(false);
  useEffect(() => {
    function outside(event: PointerEvent) {
      if (event.target instanceof Node && !ref.current?.contains(event.target))
        setOpen(false);
    }
    function escape(event: KeyboardEvent) {
      if (event.key === "Escape" && ref.current?.open) {
        setOpen(false);
        ref.current.querySelector("summary")?.focus();
      }
    }
    document.addEventListener("pointerdown", outside);
    document.addEventListener("keydown", escape);
    return () => {
      document.removeEventListener("pointerdown", outside);
      document.removeEventListener("keydown", escape);
    };
  }, []);
  return (
    <details className={`sidebar-switcher ${className}`} ref={ref} open={open}>
      <summary
        aria-label={label}
        onClick={(event) => {
          event.preventDefault();
          setOpen((previous) => !previous);
        }}
      >
        {trigger}
        <ChevronDown size={15} className="switcher-chevron" />
      </summary>
      <div className="switcher-options" role="group" aria-label={label}>
        {children(() => setOpen(false))}
      </div>
    </details>
  );
}

export function WorkspaceSwitcher({
  workspace,
  workspaces,
  onCreate,
}: {
  workspace: Workspace;
  workspaces: Workspace[];
  onCreate: () => void;
}) {
  return (
    <Switcher
      label="选择工作空间"
      className="workspace-switcher"
      trigger={
        <>
          <span className="workspace-tile">
            {workspace.name.slice(0, 1).toUpperCase()}
          </span>
          <span className="workspace-identity">
            <strong title={workspace.name}>{workspace.name}</strong>
            <small>工作空间</small>
          </span>
        </>
      }
    >
      {(close) => (
        <>
          <div className="switcher-heading">我的工作空间</div>
          {workspaces.map((space) => (
            <Link
              key={space.id}
              to={`/workspaces/${space.id}/projects`}
              onClick={close}
              className={space.id === workspace.id ? "chosen" : undefined}
            >
              <span className="workspace-tile small">
                {space.name.slice(0, 1).toUpperCase()}
              </span>
              <span>{space.name}</span>
              {space.id === workspace.id && <Check size={16} />}
            </Link>
          ))}
          <div className="switcher-divider" />
          <button
            type="button"
            onClick={() => {
              close();
              onCreate();
            }}
          >
            <Plus size={17} />
            创建工作空间
          </button>
        </>
      )}
    </Switcher>
  );
}

export function ProjectSwitcher({
  projects,
  selected,
  pending,
  onChoose,
}: {
  projects: Project[];
  selected?: Project;
  pending: boolean;
  onChoose: (id: string) => void;
}) {
  const [search, setSearch] = useState("");
  const filtered = projects.filter((project) =>
    `${project.name} ${project.projectKey}`
      .toLowerCase()
      .includes(search.toLowerCase()),
  );
  return (
    <Switcher
      label="选择项目"
      className="project-switcher"
      trigger={
        <>
          <Package size={20} />
          <span className="project-switcher-name" title={selected?.name}>
            {selected?.name ?? "选择项目"}
          </span>
        </>
      }
    >
      {(close) => (
        <>
          <label className="switcher-search">
            <Search size={16} />
            <input
              aria-label="搜索可访问项目"
              value={search}
              onChange={(event) => setSearch(event.target.value)}
              placeholder="搜索项目…"
            />
          </label>
          {filtered.map((project) => (
            <button
              type="button"
              key={project.id}
              className={project.id === selected?.id ? "chosen" : undefined}
              onClick={() => {
                close();
                onChoose(project.id);
              }}
            >
              <Package size={17} />
              <span>{project.name}</span>
              {project.id === selected?.id && <Check size={16} />}
            </button>
          ))}
          {!filtered.length && (
            <p className="switcher-empty">
              {pending
                ? "正在加载项目…"
                : search
                  ? "没有匹配项目"
                  : "暂无可访问项目"}
            </p>
          )}
          <div className="switcher-divider" />
          <button
            type="button"
            onClick={() => {
              close();
              onChoose("");
            }}
          >
            <Package size={17} />
            查看全部项目
          </button>
        </>
      )}
    </Switcher>
  );
}
