import { queryOptions } from "@tanstack/react-query";
import { api } from "../../shared/api";

export interface GitConnection {
  connected: boolean;
  repositoryUrl: string;
  fullName: string;
  defaultBranch: string;
  autoCreate: boolean;
  version: number;
}

export interface GitBranch {
  state:
    | "UNMANAGED"
    | "PENDING"
    | "CREATING"
    | "READY"
    | "FAILED"
    | "NEEDS_CONFIRMATION";
  branch: string;
  repositoryUrl: string | null;
  branchUrl: string | null;
  baseBranch: string | null;
  baseSha: string | null;
  error: string | null;
}

export function gitConnectionQueryOptions(projectId: string) {
  return queryOptions({
    queryKey: ["git-connection", projectId],
    queryFn: ({ signal }) =>
      api<GitConnection>(
        `/projects/${projectId}/git`,
        "GET",
        undefined,
        signal,
      ),
    staleTime: 15_000,
  });
}

export function gitBranchQueryOptions(issueId?: string) {
  return queryOptions({
    queryKey: ["git-branch", issueId],
    queryFn: ({ signal }) =>
      api<GitBranch>(`/issues/${issueId}/git-branch`, "GET", undefined, signal),
    enabled: !!issueId,
    staleTime: 3_000,
    refetchInterval: (query) =>
      query.state.data?.state === "PENDING" ||
      query.state.data?.state === "CREATING"
        ? 1_500
        : false,
  });
}
