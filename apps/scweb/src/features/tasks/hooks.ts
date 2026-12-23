import { useQuery } from "@tanstack/react-query";
import type { TaskScope } from "../../shared/types";
import { issueListQueryOptions, taskMembershipQueryOptions } from "./queries";

export function useIssues(projectId?: string, scope?: TaskScope) {
  return useQuery(issueListQueryOptions(projectId, scope));
}

export function useTaskMembership(issueId?: string) {
  return useQuery(taskMembershipQueryOptions(issueId));
}
