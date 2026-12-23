import { useEffect, useState } from "react";
import {
  QueryClientProvider,
  useQuery,
  useQueryClient,
} from "@tanstack/react-query";
import {
  HashRouter,
  Navigate,
  Outlet,
  Route,
  Routes,
  useLocation,
} from "react-router-dom";
import { api, ApiError, resetCsrf } from "./shared/api";
import type { Profile } from "./shared/types";
import { ErrorBoundary, ErrorNotice } from "./shared/ui";
import { StartupScreen } from "./shared/StartupScreen";
import { ProfileContext, createQueryClient } from "./shared/session";
import { SpacesPage, InvitePage } from "./features/workspaces/SpacesPage";
import { WorkspaceLayout } from "./features/workspaces/WorkspaceLayout";
import { WorkspaceStartup } from "./features/workspaces/WorkspaceStartup";
import { ProjectsPage } from "./features/projects/ProjectsPage";
import { ProjectSettings } from "./features/settings/ProjectSettingsPage";
import { WorkspaceSettings } from "./features/settings/WorkspaceSettingsPage";
import { MembersPage } from "./features/members/MembersPage";
import { TasksPage } from "./features/tasks/TasksPage";
import { TaskPage } from "./features/tasks/TaskPage";
import { CoordinationIndexPage } from "./features/coordination/CoordinationIndexPage";
import { CoordinationRoomPage } from "./features/coordination/CoordinationRoomPage";
import { PersonalTasksPage } from "./features/tasks/PersonalTasksPage";
import { ProjectTaskLayout } from "./features/tasks/ProjectTaskLayout";
import { InboxPage } from "./features/notifications/InboxPage";
import {
  ArchiveListPage,
  ArchiveDetailPage,
} from "./features/archives/ArchivePages";
import { HomePage } from "./features/home/HomePage";
import { AuthPage } from "./features/auth/AuthPage";
import { getAuthDestination } from "./features/auth/redirect";
import "./features/home/home.css";
import "./features/auth/auth.css";
import "./features/tasks/tasks.css";
import "./features/tasks/project-layout.css";
import "./features/activity/collaboration.css";
import "./features/workspaces/workbench.css";

function Session() {
  const client = useQueryClient();
  const location = useLocation();
  const me = useQuery({
    queryKey: ["session"],
    queryFn: async ({ signal }) => {
      try {
        return await api<Profile>("/auth/me", "GET", undefined, signal);
      } catch (error) {
        if (error instanceof ApiError && error.status === 401) return null;
        throw error;
      }
    },
    retry: false,
  });
  useEffect(() => {
    const expire = () => {
      resetCsrf();
      client.setQueryData(["session"], null);
    };
    window.addEventListener("session-expired", expire);
    return () => window.removeEventListener("session-expired", expire);
  }, [client]);
  if (location.pathname === "/") return <HomePage signedIn={!!me.data} />;
  if (location.pathname === "/login" || location.pathname === "/register")
    return me.data ? (
      <Navigate to={getAuthDestination(location.search)} replace />
    ) : (
      <AuthPage
        key={location.pathname}
        register={location.pathname === "/register"}
      />
    );
  if (me.isPending) return <StartupScreen />;
  if (me.error)
    return (
      <main className="auth-page">
        <section className="auth-card">
          <h1>连接服务失败</h1>
          <ErrorNotice error={me.error} />
          <button onClick={() => void me.refetch()}>重试连接</button>
          <a className="text-button" href="#/">
            返回首页
          </a>
        </section>
      </main>
    );
  if (!me.data)
    return (
      <Navigate
        to={`/login?next=${encodeURIComponent(location.pathname + location.search)}`}
        replace
      />
    );
  return (
    <ProfileContext value={me.data}>
      <Authenticated key={me.data.id} />
    </ProfileContext>
  );
}

function Authenticated() {
  const [client] = useState(createQueryClient);
  return (
    <QueryClientProvider client={client}>
      <WorkspaceStartup>
        {(location) => (
          <Routes location={location}>
            <Route path="/spaces" element={<SpacesPage />} />
            <Route path="/inbox" element={<InboxPage />} />
            <Route path="/invite/:token" element={<InvitePage />} />
            <Route
              path="/workspaces/:workspaceId"
              element={<WorkspaceLayout />}
            >
              <Route index element={<Navigate to="projects" replace />} />
              <Route path="inbox" element={<InboxPage />} />
              <Route path="coordination" element={<CoordinationIndexPage />} />
              <Route
                path="coordination/:rootId"
                element={<CoordinationRoomPage />}
              />
              <Route
                path="tasks/assigned"
                element={<PersonalTasksPage key="assigned" view="assigned" />}
              />
              <Route
                path="tasks/participating"
                element={
                  <PersonalTasksPage key="participating" view="participating" />
                }
              />
              <Route
                path="archives/projects"
                element={<ArchiveListPage scope="projects" />}
              />
              <Route
                path="archives/:kind/:id"
                element={<ArchiveDetailPage />}
              />
              <Route path="projects" element={<ProjectsPage />} />
              <Route
                path="members"
                element={<MembersPage scope="workspace" />}
              />
              <Route path="settings" element={<WorkspaceSettings />} />
              <Route path="projects/:projectId" element={<Outlet />}>
                <Route index element={<Navigate to="tasks" replace />} />
                <Route element={<ProjectTaskLayout />}>
                  <Route path="tasks" element={<TasksPage />} />
                  <Route path="issues/:issueId" element={<TaskPage />} />
                </Route>
                <Route
                  path="members"
                  element={<MembersPage scope="project" />}
                />
                <Route path="settings" element={<ProjectSettings />} />
                <Route
                  path="archives"
                  element={<ArchiveListPage scope="issues" />}
                />
              </Route>
            </Route>
            <Route path="*" element={<Navigate to="/spaces" replace />} />
          </Routes>
        )}
      </WorkspaceStartup>
    </QueryClientProvider>
  );
}

export default function App() {
  const [client] = useState(createQueryClient);
  return (
    <ErrorBoundary>
      <QueryClientProvider client={client}>
        <HashRouter useTransitions={false}>
          <Session />
        </HashRouter>
      </QueryClientProvider>
    </ErrorBoundary>
  );
}
