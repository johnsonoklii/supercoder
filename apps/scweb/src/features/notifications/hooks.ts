import { useQuery } from "@tanstack/react-query";
import { api } from "../../shared/api";
import {
  inboxCountQueryOptions,
  pendingInvitationsQueryOptions,
} from "./queries";

export function useInboxCount() {
  return useQuery(inboxCountQueryOptions());
}
export function usePendingInvitations() {
  return useQuery(pendingInvitationsQueryOptions());
}
export function useTaskUnread(projectId: string) {
  return useQuery({
    queryKey: ["task-unread", projectId],
    queryFn: ({ signal }) =>
      api<{ issueId: string; lastMessageId: number; unreadCount: number }[]>(
        `/projects/${projectId}/unread-tasks`,
        "GET",
        undefined,
        signal,
      ),
    refetchInterval: 5_000,
  });
}
