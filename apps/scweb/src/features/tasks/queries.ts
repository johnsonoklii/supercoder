import { infiniteQueryOptions, queryOptions } from "@tanstack/react-query";
import { api } from "../../shared/api";
import type {
  Issue,
  Message,
  TaskMembership,
  TaskScope,
} from "../../shared/types";

export function issueListQueryOptions(projectId?: string, scope?: TaskScope) {
  return queryOptions({
    staleTime: 15_000,
    queryKey: ["issues", projectId, scope ?? "visible"],
    queryFn: ({ signal }) =>
      api<Issue[]>(
        `/projects/${projectId}/issues${scope ? `?scope=${scope}` : ""}`,
        "GET",
        undefined,
        signal,
      ),
    enabled: !!projectId,
    refetchInterval: 15_000,
  });
}

export function issueQueryOptions(issueId?: string) {
  return queryOptions({
    staleTime: 10_000,
    queryKey: ["issue", issueId],
    queryFn: ({ signal }) =>
      api<Issue>(`/issues/${issueId}`, "GET", undefined, signal),
    enabled: !!issueId,
    refetchInterval: 10_000,
  });
}

export function taskMembershipQueryOptions(issueId?: string) {
  return queryOptions({
    staleTime: 10_000,
    queryKey: ["task-members", issueId],
    queryFn: ({ signal }) =>
      api<TaskMembership>(
        `/issues/${issueId}/members`,
        "GET",
        undefined,
        signal,
      ),
    enabled: !!issueId,
    refetchInterval: 10_000,
  });
}

export function discussionQueryOptions(issueId: string) {
  return infiniteQueryOptions({
    queryKey: ["messages", issueId],
    staleTime: 3_000,
    initialPageParam: 0,
    queryFn: ({ pageParam, signal }) =>
      api<Message[]>(
        `/issues/${issueId}/messages?before=${pageParam}&limit=50`,
        "GET",
        undefined,
        signal,
      ),
    getNextPageParam: (page) => (page.length === 50 ? page[0]?.id : undefined),
    refetchInterval: 3_000,
  });
}
