import { infiniteQueryOptions, queryOptions } from "@tanstack/react-query";
import { api } from "../../shared/api";
import type { Issue } from "../../shared/types";

export interface ArchiveResource {
  workspaceId: string;
  projectId: string;
  issueId: string | null;
  title: string;
  projectName: string;
  workspaceName: string;
  parentId: string | null;
  archived: boolean;
  projectArchived: boolean;
  version: number;
  archivedBy: string | null;
  archivedByName: string | null;
  archivedAt: string | null;
  archiveReason: string | null;
}

export interface ArchiveDetail {
  resource: ArchiveResource;
  issue: Issue | null;
}

export function archiveListQueryOptions(
  scope: "projects" | "issues",
  workspaceId?: string,
  projectId?: string,
) {
  return infiniteQueryOptions({
    queryKey: ["archives", scope, workspaceId, projectId],
    initialPageParam: 0,
    queryFn: ({ pageParam, signal }) =>
      api<ArchiveResource[]>(
        scope === "projects"
          ? `/workspaces/${workspaceId}/archived-projects?offset=${pageParam}`
          : `/projects/${projectId}/archived-issues?offset=${pageParam}`,
        "GET",
        undefined,
        signal,
      ),
    getNextPageParam: (page, pages) =>
      page.length === 50 ? pages.length * 50 : undefined,
  });
}

export function archiveDetailQueryOptions(kind?: string, id?: string) {
  return queryOptions({
    queryKey: ["archive-detail", kind, id],
    queryFn: ({ signal }) =>
      api<ArchiveDetail>(`/archives/${kind}/${id}`, "GET", undefined, signal),
    enabled: kind === "issues" || kind === "projects",
    staleTime: 10_000,
  });
}
