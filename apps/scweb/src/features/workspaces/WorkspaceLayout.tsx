import { Link, useLocation, useParams } from "react-router-dom";
import { useQuery } from "@tanstack/react-query";
import { api } from "../../shared/api";
import type { Workspace } from "../../shared/types";
import { ErrorNotice } from "../../shared/ui";
import { WorkspaceSkeleton } from "../../shared/LoadingSkeleton";
import { WorkspaceContext } from "./hooks";
import { WorkbenchFrame } from "./WorkbenchFrame";

export function WorkspaceLayout() {
  const { workspaceId } = useParams();
  const location = useLocation();
  const workspaces = useQuery({
    queryKey: ["workspaces"],
    queryFn: ({ signal }) =>
      api<Workspace[]>("/workspaces", "GET", undefined, signal),
  });
  const workspace = workspaces.data?.find((space) => space.id === workspaceId);
  if (workspaces.isPending)
    return <WorkspaceSkeleton tasks={location.pathname.endsWith("/tasks")} />;
  if (!workspace)
    return (
      <main className="page">
        <ErrorNotice
          error={workspaces.error ?? new Error("工作空间不可访问")}
        />
        <Link to="/spaces">返回空间选择</Link>
      </main>
    );
  return (
    <WorkspaceContext value={workspace}>
      <WorkbenchFrame
        key={workspace.id}
        workspace={workspace}
        workspaces={workspaces.data ?? []}
      />
    </WorkspaceContext>
  );
}
