import { useId, useState } from "react";
import { Link, NavLink, useLocation } from "react-router-dom";
import {
  Archive,
  ChevronDown,
  ChevronRight,
  FolderKanban,
  PanelLeftClose,
  Plus,
  Search,
  Users,
  Settings,
  Network,
} from "lucide-react";
import type { Project, Workspace } from "../../shared/types";
import { ErrorNotice } from "../../shared/ui";
import { WorkspaceSwitcher } from "./WorkspaceSwitchers";
import { ProjectTaskRail } from "../tasks/ProjectTaskRail";
import { InboxLink } from "../notifications/InboxLink";
import { PersonalTaskNavigation } from "../tasks/PersonalTaskNavigation";

export function WorkbenchNavigation({
  workspace,
  workspaces,
  projects,
  selectedProject,
  discussion,
  section,
  error,
  onCreateSpace,
  onCreateProject,
  onCreateTask,
  onClose,
  onNavigate,
}: {
  workspace: Workspace;
  workspaces: Workspace[];
  projects: Project[];
  selectedProject?: Project;
  discussion: boolean;
  section: "members" | "settings" | null;
  error: unknown;
  onCreateSpace: () => void;
  onCreateProject: () => void;
  onCreateTask: (project: Project) => void;
  onClose: () => void;
  onNavigate: () => void;
}) {
  const [search, setSearch] = useState("");
  const [expandedTasks, setExpandedTasks] = useState<
    Record<string, { open: boolean; routeKey: string }>
  >({});
  const location = useLocation();
  const taskListId = useId();
  const base = `/workspaces/${workspace.id}`;
  const projectBase = selectedProject
    ? `${base}/projects/${selectedProject.id}`
    : null;
  const filtered = projects.filter((project) =>
    `${project.name} ${project.projectKey}`
      .toLocaleLowerCase()
      .includes(search.toLocaleLowerCase()),
  );
  return (
    <div className="workbench-navigation-content">
      <header className="workbench-navigation-heading">
        <strong>
          {section === "members"
            ? "成员"
            : section === "settings"
              ? "设置"
              : "工作"}
        </strong>
        <button
          className="icon"
          aria-label="收起侧边导航"
          title="收起侧边导航"
          onClick={onClose}
        >
          <PanelLeftClose size={18} />
        </button>
      </header>
      <WorkspaceSwitcher
        workspace={workspace}
        workspaces={workspaces}
        onCreate={onCreateSpace}
      />
      <div className="workbench-navigation-scroll">
        <nav className="workbench-views" aria-label="工作视图">
          <div className="workbench-section-label">
            {section ? "管理范围" : "视图"}
          </div>
          {section ? (
            <>
              <NavLink to={`${base}/${section}`} end onClick={onNavigate}>
                {section === "members" ? (
                  <Users size={17} />
                ) : (
                  <Settings size={17} />
                )}
                工作空间{section === "members" ? "成员" : "设置"}
              </NavLink>
              {projectBase && (
                <NavLink to={`${projectBase}/${section}`} onClick={onNavigate}>
                  <FolderKanban size={17} />
                  项目{section === "members" ? "成员" : "设置"}
                </NavLink>
              )}
            </>
          ) : (
            <>
              <InboxLink to={`${base}/inbox`} onNavigate={onNavigate} />
              <NavLink to={`${base}/coordination`} onClick={onNavigate}>
                <Network size={18} />
                跨项目协作
              </NavLink>
              <PersonalTaskNavigation
                key={`${workspace.id}-assigned`}
                workspaceId={workspace.id}
                view="assigned"
                onNavigate={onNavigate}
              />
              <PersonalTaskNavigation
                key={`${workspace.id}-participating`}
                workspaceId={workspace.id}
                view="participating"
                onNavigate={onNavigate}
              />
            </>
          )}
        </nav>
        {!section && (
          <section className="workbench-projects" aria-label="项目导航">
            <header className="workbench-section-label">
              <NavLink
                className="workbench-project-index-link"
                to={`${base}/projects`}
                end
                aria-label="项目列表"
                title="查看项目列表"
                onClick={onNavigate}
              >
                项目 <span className="workbench-count">{projects.length}</span>
              </NavLink>
              <button
                className="icon"
                aria-label="侧栏创建项目"
                title="创建项目"
                onClick={onCreateProject}
              >
                <Plus size={16} />
              </button>
            </header>
            {projects.length > 4 && (
              <label className="workbench-project-search">
                <Search size={14} />
                <input
                  aria-label="搜索侧栏项目"
                  placeholder="搜索项目"
                  value={search}
                  onChange={(event) => setSearch(event.target.value)}
                />
              </label>
            )}
            <ErrorNotice error={error} />
            {filtered.map((project) => {
              const saved = expandedTasks[project.id];
              const autoOpen = discussion && project.id === selectedProject?.id;
              const open =
                autoOpen && saved?.routeKey !== location.key
                  ? true
                  : (saved?.open ?? false);
              const tasksId = `${taskListId}-${project.id}`;
              return (
                <div key={project.id} className="workbench-project-group">
                  <div
                    className={`workbench-project-heading${project.id === selectedProject?.id ? " is-selected" : ""}`}
                  >
                    <button
                      type="button"
                      className="icon workbench-project-toggle"
                      aria-label={`${open ? "收起" : "展开"}${project.name}的任务`}
                      aria-expanded={open}
                      aria-controls={tasksId}
                      onClick={() =>
                        setExpandedTasks((previous) => ({
                          ...previous,
                          [project.id]: { open: !open, routeKey: location.key },
                        }))
                      }
                    >
                      {open ? (
                        <ChevronDown size={14} />
                      ) : (
                        <ChevronRight size={14} />
                      )}
                    </button>
                    <Link
                      className="workbench-project-link"
                      to={`${base}/projects/${project.id}/tasks`}
                      onClick={() => {
                        setExpandedTasks((previous) => ({
                          ...previous,
                          [project.id]: { open: true, routeKey: location.key },
                        }));
                        onNavigate();
                      }}
                      title={project.name}
                    >
                      <FolderKanban size={16} />
                      <span>{project.name}</span>
                      <small>{project.projectKey}</small>
                    </Link>
                    <button
                      type="button"
                      className="icon workbench-project-create"
                      aria-label={`为${project.name}创建任务`}
                      title="创建任务"
                      onClick={() => onCreateTask(project)}
                    >
                      <Plus size={15} />
                    </button>
                  </div>
                  <div id={tasksId} hidden={!open}>
                    {open && (
                      <ProjectTaskRail
                        project={project}
                        onNavigate={onNavigate}
                      />
                    )}
                  </div>
                </div>
              );
            })}
            {!filtered.length && !error && (
              <p className="workbench-navigation-empty">
                {search ? "没有匹配的项目" : "暂无可访问项目"}
              </p>
            )}
          </section>
        )}
      </div>
      <footer className="workbench-navigation-footer">
        <Link to={`${base}/archives/projects`} onClick={onNavigate}>
          <Archive size={15} />
          已归档项目
        </Link>
        <span>
          supercoder<span className="brand-dot">.</span>
        </span>
      </footer>
    </div>
  );
}
