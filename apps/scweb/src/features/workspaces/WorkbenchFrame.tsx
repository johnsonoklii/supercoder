import { useContext, useEffect, useState } from "react";
import {
  Link,
  NavLink,
  Outlet,
  useLocation,
  useMatch,
  useNavigate,
} from "react-router-dom";
import { useQuery } from "@tanstack/react-query";
import { BriefcaseBusiness, Settings, Users } from "lucide-react";
import type { Project, Status, Workspace } from "../../shared/types";
import { api } from "../../shared/api";
import { useProfile } from "../../shared/session";
import { Modal } from "../../shared/ui";
import { AccountMenu } from "./AccountMenu";
import { CreateWorkspace } from "./SpacesPage";
import { IssueForm } from "../tasks/IssueForm";
import { ProjectForm } from "../projects/ProjectsPage";
import { WorkbenchNavigation } from "./WorkbenchNavigation";
import {
  WorkspaceNavigationContext,
  WorkspaceTransitionContext,
} from "./navigation";

export function WorkbenchFrame({
  workspace,
  workspaces,
}: {
  workspace: Workspace;
  workspaces: Workspace[];
}) {
  const profile = useProfile();
  const transition = useContext(WorkspaceTransitionContext);
  const navigate = useNavigate();
  const location = useLocation();
  const match = useMatch("/workspaces/:workspaceId/projects/:projectId/*");
  const projectId = match?.params.projectId;
  const personalView = !!useMatch("/workspaces/:workspaceId/tasks/:view");
  const discussion = !!useMatch(
    "/workspaces/:workspaceId/projects/:projectId/issues/:issueId",
  );
  const preferenceKey = `supercoder:last-project:v1:${profile.id}:${workspace.id}`;
  const preferredProjectId = localStorage.getItem(preferenceKey);
  const [collapsed, setCollapsed] = useState(false);
  const [drawerOpen, setDrawerOpen] = useState(false);
  const [modal, setModal] = useState<"space" | "project" | "task" | null>(null);
  const [taskProject, setTaskProject] = useState<Project | null>(null);
  const [taskStatus, setTaskStatus] = useState<Status>("BACKLOG");
  const projects = useQuery({
    queryKey: ["projects", workspace.id],
    queryFn: ({ signal }) =>
      api<Project[]>(
        `/workspaces/${workspace.id}/projects`,
        "GET",
        undefined,
        signal,
      ),
  });
  const selectedProject = projects.data?.find(
    (project) => project.id === (projectId ?? preferredProjectId),
  );
  const section = location.pathname.endsWith("/members")
    ? "members"
    : location.pathname.endsWith("/settings")
      ? "settings"
      : null;
  const base = `/workspaces/${workspace.id}`;

  useEffect(() => {
    localStorage.setItem(
      `supercoder:last-space:v1:${profile.id}`,
      workspace.id,
    );
    if (selectedProject)
      localStorage.setItem(preferenceKey, selectedProject.id);
  }, [profile.id, workspace.id, selectedProject, preferenceKey]);
  useEffect(() => {
    const desktop = window.matchMedia("(min-width: 1001px)");
    const closeDrawer = () => {
      if (desktop.matches) setDrawerOpen(false);
    };
    desktop.addEventListener("change", closeDrawer);
    return () => desktop.removeEventListener("change", closeDrawer);
  }, []);

  function toggleNavigation() {
    if (window.matchMedia("(min-width: 1001px)").matches)
      setCollapsed((previous) => !previous);
    else setDrawerOpen((previous) => !previous);
  }
  function openModal(next: "space" | "project" | "task") {
    setDrawerOpen(false);
    setModal(next);
  }
  function createProjectTask(project: Project, status: Status = "BACKLOG") {
    setTaskProject(project);
    setTaskStatus(status);
    openModal("task");
  }
  function createTask(status?: Status) {
    if (selectedProject) createProjectTask(selectedProject, status);
  }
  const navigation = (
    <WorkbenchNavigation
      workspace={workspace}
      workspaces={workspaces}
      projects={projects.data ?? []}
      selectedProject={
        personalView || location.pathname === `${base}/projects`
          ? undefined
          : selectedProject
      }
      discussion={discussion}
      section={section}
      error={projects.error}
      onCreateSpace={() => openModal("space")}
      onCreateProject={() => openModal("project")}
      onCreateTask={createProjectTask}
      onClose={toggleNavigation}
      onNavigate={() => setDrawerOpen(false)}
    />
  );

  return (
    <WorkspaceNavigationContext value={{ toggleNavigation, createTask }}>
      <div
        className={`app-shell workbench-shell${collapsed ? " navigation-collapsed" : ""}`}
      >
        <aside className="workbench-app-rail" aria-label="主要导航">
          <Link
            to={`${base}/projects`}
            className="workbench-mark"
            aria-label="工作台主页"
            title="工作台主页"
          >
            S<span>.</span>
          </Link>
          <nav>
            <Link
              to={
                selectedProject
                  ? `${base}/projects/${selectedProject.id}/tasks`
                  : `${base}/projects`
              }
              className={!section ? "active" : undefined}
              aria-current={!section ? "page" : undefined}
              title="工作"
            >
              <BriefcaseBusiness size={21} />
              <span>工作</span>
            </Link>
            <NavLink
              to={`${base}/members`}
              className={section === "members" ? "active" : undefined}
              title="成员"
            >
              <Users size={21} />
              <span>成员</span>
            </NavLink>
          </nav>
          <div className="workbench-rail-bottom">
            <NavLink
              to={`${base}/settings`}
              className={section === "settings" ? "active" : undefined}
              title="设置"
            >
              <Settings size={21} />
              <span>设置</span>
            </NavLink>
            <AccountMenu compact />
          </div>
        </aside>
        <aside className="workbench-navigation" aria-label="侧边导航">
          {navigation}
        </aside>
        <main
          className="workspace-main workbench-main"
          aria-busy={transition.pending}
          inert={transition.changingPage}
        >
          <div className="workbench-page-content">
            <Outlet />
          </div>
        </main>
      </div>
      {drawerOpen && (
        <Modal title="工作导航" onClose={() => setDrawerOpen(false)}>
          <div className="workbench-navigation-drawer">{navigation}</div>
        </Modal>
      )}
      {modal === "space" && <CreateWorkspace onClose={() => setModal(null)} />}
      {modal === "project" && (
        <Modal title="创建项目" onClose={() => setModal(null)}>
          <ProjectForm onDone={() => setModal(null)} />
        </Modal>
      )}
      {modal === "task" && taskProject && (
        <Modal title="创建任务" onClose={() => setModal(null)}>
          <IssueForm
            project={taskProject}
            initialStatus={taskStatus}
            onDone={(issue) => {
              setModal(null);
              navigate(`${base}/projects/${taskProject.id}/issues/${issue.id}`);
            }}
          />
        </Modal>
      )}
    </WorkspaceNavigationContext>
  );
}
