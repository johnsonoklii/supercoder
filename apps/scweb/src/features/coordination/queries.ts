import { queryOptions } from "@tanstack/react-query";
import type { QueryClient } from "@tanstack/react-query";
import { api } from "../../shared/api";
import type { Status } from "../../shared/types";

export interface Invitation {
  id: string;
  rootId: string;
  rootTitle: string;
  projectName: string;
  title: string;
  brief: string;
  createdAt: string;
}
export interface CoordinationIndex {
  rooms: {
    id: string;
    workspaceId: string;
    projectName: string;
    projectKey: string;
    number: number;
    title: string;
    status: string;
    publishedRevision: number;
  }[];
  invitations: Invitation[];
}
export interface CoordinationLink {
  id: string;
  title: string;
  brief: string;
  projectId: string;
  projectName: string;
  projectKey: string;
  ownerId: string;
  ownerName: string;
  state: "PENDING" | "ACCEPTED" | "REJECTED" | "CANCELLED";
  childId: string | null;
  childNumber: number | null;
  childStatus: string | null;
  adoptedRevision: number;
  accessible: boolean;
  eligible: boolean;
}
export interface Baseline {
  id: string;
  rootId: string;
  revision: number;
  requirements: string;
  protocol: string;
  acceptance: string;
  createdBy: string;
  createdAt: string;
}
export interface Delivery {
  id: string;
  linkId: string;
  revision: number;
  summary: string;
  commitSha: string;
  testReport: string;
  state: "SUBMITTED" | "ACCEPTED" | "CHANGES_REQUESTED";
  reviewNote: string | null;
  createdAt: string;
}
export interface CoordinationRoom {
  id: string;
  workspaceId: string;
  projectId: string;
  projectKey: string;
  number: number;
  title: string;
  description: string;
  acceptance: string;
  status: Status;
  taskVersion: number;
  manager: boolean;
  ownerId: string;
  revision: number;
  publishedRevision: number;
  requiredConfirmers: { id: string; displayName: string }[];
  links: CoordinationLink[];
  baselines: { baseline: Baseline; confirmedBy: string[] }[];
  deliveries: Delivery[];
  events: {
    id: number;
    actorName: string;
    detail: string;
    createdAt: string;
  }[];
}
export interface ChildCoordination {
  rootId: string;
  workspaceId: string;
  title: string;
  brief: string;
  publishedRevision: number;
  adoptedRevision: number;
  baseline: Baseline | null;
  canOpenRoom: boolean;
  canDeliver: boolean;
  deliveries: Delivery[];
}
export interface CoordinationNotice {
  id: string;
  rootId: string;
  workspaceId: string;
  title: string;
  detail: string;
  createdAt: string;
  readAt: string | null;
  destination: "INVITATION" | "BASELINE" | "DELIVERIES" | "TASK" | "ACTIVITY";
  projectId: string | null;
  issueId: string | null;
}
export function coordinationIndexOptions(workspaceId: string) {
  return queryOptions({
    queryKey: ["coordination-index", workspaceId],
    queryFn: ({ signal }) =>
      api<CoordinationIndex>(
        `/workspaces/${workspaceId}/coordination`,
        "GET",
        undefined,
        signal,
      ),
    staleTime: 5000,
    refetchInterval: 10000,
  });
}
export function coordinationRoomOptions(id?: string) {
  return queryOptions({
    queryKey: ["coordination-room", id],
    queryFn: ({ signal }) =>
      api<CoordinationRoom>(`/coordination/${id}`, "GET", undefined, signal),
    enabled: !!id,
    staleTime: 3000,
    refetchInterval: 5000,
  });
}
export function childCoordinationOptions(id?: string) {
  return queryOptions({
    queryKey: ["child-coordination", id],
    queryFn: async ({ signal }) =>
      (await api<ChildCoordination | null | undefined>(
        `/issues/${id}/coordination`,
        "GET",
        undefined,
        signal,
      )) ?? null,
    enabled: !!id,
    staleTime: 3000,
    refetchInterval: 10000,
  });
}
export function coordinationNoticesOptions() {
  return queryOptions({
    queryKey: ["coordination-notices"],
    queryFn: ({ signal }) =>
      api<CoordinationNotice[]>(
        "/coordination-notices",
        "GET",
        undefined,
        signal,
      ),
    staleTime: 5000,
    refetchInterval: 10000,
  });
}
export async function refreshCoordination(client: QueryClient) {
  await Promise.all(
    [
      "coordination-room",
      "coordination-index",
      "child-coordination",
      "coordination-notices",
      "issues",
      "issue",
      "projects",
      "personal-tasks",
    ].map((key) => client.invalidateQueries({ queryKey: [key] })),
  );
}
