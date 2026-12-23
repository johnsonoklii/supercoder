import { infiniteQueryOptions, queryOptions } from "@tanstack/react-query";
import { api } from "../../shared/api";
import type { Invitation } from "../../shared/types";

export interface Notification {
  id: number;
  kind: string;
  readAt: string | null;
  createdAt: string;
  actorName: string | null;
  title: string;
  excerpt: string;
  workspaceId: string | null;
  workspaceName: string | null;
  projectId: string | null;
  projectName: string | null;
  issueId: string | null;
  messageId: number | null;
  accessible: boolean;
  archived: boolean;
}

export function notificationQueryOptions(unread = false, kind = "") {
  return infiniteQueryOptions({
    queryKey: ["notifications", unread, kind],
    initialPageParam: 0,
    queryFn: ({ pageParam, signal }) =>
      api<Notification[]>(
        `/notifications?before=${pageParam}&unread=${unread}&kind=${kind}`,
        "GET",
        undefined,
        signal,
      ),
    getNextPageParam: (page) =>
      page.length === 50 ? page.at(-1)?.id : undefined,
    refetchInterval: 10_000,
  });
}

export function inboxCountQueryOptions() {
  return queryOptions({
    queryKey: ["notifications-count"],
    queryFn: ({ signal }) =>
      api<{ unread: number; latestId: number }>(
        "/notifications/count",
        "GET",
        undefined,
        signal,
      ),
    refetchInterval: 10_000,
  });
}

export function pendingInvitationsQueryOptions() {
  return queryOptions({
    queryKey: ["invitations"],
    queryFn: ({ signal }) =>
      api<Invitation[]>("/invitations", "GET", undefined, signal),
    refetchInterval: 15_000,
  });
}
