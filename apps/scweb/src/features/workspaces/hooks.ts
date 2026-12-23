import { createContext, useContext } from "react";
import { useParams } from "react-router-dom";
import { queryOptions, useQuery } from "@tanstack/react-query";
import { api } from "../../shared/api";
import type { Project, Workspace } from "../../shared/types";

export const WorkspaceContext = createContext<Workspace | null>(null);

export function useWorkspace(): Workspace {
  const workspace = useContext(WorkspaceContext);
  if (!workspace) throw new Error("请选择工作空间");
  return workspace;
}

export function projectQueryOptions(projectId?: string, workspaceId?: string) {
  return queryOptions({
    queryKey: ["project", projectId, workspaceId],
    queryFn: async ({ signal }) => {
      const project = await api<Project>(
        `/projects/${projectId}`,
        "GET",
        undefined,
        signal,
      );
      if (project.workspaceId !== workspaceId)
        throw new Error("项目不属于当前工作空间");
      return project;
    },
    enabled: !!projectId,
  });
}

export function useProject() {
  const { projectId, workspaceId } = useParams();
  return useQuery(projectQueryOptions(projectId, workspaceId));
}
