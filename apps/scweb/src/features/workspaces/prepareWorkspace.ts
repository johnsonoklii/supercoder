import { queryOptions } from "@tanstack/react-query";
import type { QueryClient } from "@tanstack/react-query";
import { matchPath } from "react-router-dom";
import { api } from "../../shared/api";
import type {
  Invitation,
  Member,
  Project,
  Workspace,
  Message,
} from "../../shared/types";
import { activityQueryOptions } from "../activity/queries";
import {
  archiveDetailQueryOptions,
  archiveListQueryOptions,
} from "../archives/queries";
import { projectQueryOptions } from "./hooks";
import {
  gitBranchQueryOptions,
  gitConnectionQueryOptions,
} from "../git/queries";
import { workspaceHome } from "./workspace-entry";
import {
  coordinationIndexOptions,
  coordinationRoomOptions,
  childCoordinationOptions,
  coordinationNoticesOptions,
} from "../coordination/queries";
import {
  personalTaskFilters,
  personalTaskQueryOptions,
  personalTaskColumns,
} from "../tasks/personal-task-queries";
import {
  inboxCountQueryOptions,
  notificationQueryOptions,
  pendingInvitationsQueryOptions,
} from "../notifications/queries";
import {
  discussionQueryOptions,
  issueListQueryOptions,
  issueQueryOptions,
  taskMembershipQueryOptions,
} from "../tasks/queries";

export async function prepareWorkspace(
  client: QueryClient,
  pathname: string,
  search: string,
  userId: string,
): Promise<void> {
  const workspace = matchPath("/workspaces/:workspaceId/*", pathname);
  const project = matchPath(
    "/workspaces/:workspaceId/projects/:projectId/*",
    pathname,
  );
  const issue = matchPath(
    "/workspaces/:workspaceId/projects/:projectId/issues/:issueId",
    pathname,
  );
  const invite = matchPath("/invite/:token", pathname);
  const personal = matchPath("/workspaces/:workspaceId/tasks/:view", pathname);
  const archive = matchPath(
    "/workspaces/:workspaceId/archives/:kind/:id",
    pathname,
  );
  const pending: Promise<void>[] = [];
  if (workspace?.params.workspaceId && pathname.endsWith("/coordination"))
    pending.push(
      client.prefetchQuery(
        coordinationIndexOptions(workspace.params.workspaceId),
      ),
    );
  const coordination = matchPath(
    "/workspaces/:workspaceId/coordination/:rootId",
    pathname,
  );
  if (coordination?.params.rootId)
    pending.push(
      client.prefetchQuery(coordinationRoomOptions(coordination.params.rootId)),
    );
  if (pathname.endsWith("/inbox"))
    pending.push(client.prefetchQuery(coordinationNoticesOptions()));

  if (workspace && pathname.endsWith("/archives/projects"))
    pending.push(
      client.prefetchInfiniteQuery(
        archiveListQueryOptions("projects", workspace.params.workspaceId),
      ),
    );
  if (project && pathname.endsWith("/archives"))
    pending.push(
      client.prefetchInfiniteQuery(
        archiveListQueryOptions(
          "issues",
          project.params.workspaceId,
          project.params.projectId,
        ),
      ),
    );
  if (
    archive &&
    (archive.params.kind === "projects" || archive.params.kind === "issues")
  ) {
    const { kind, id } = archive.params;
    pending.push(
      client
        .prefetchQuery(archiveDetailQueryOptions(kind, id))
        .then(async () => {
          const detail = client.getQueryData(
            archiveDetailQueryOptions(kind, id).queryKey,
          );
          if (!detail) return;
          const ready: Promise<void>[] = [
            client.prefetchInfiniteQuery(activityQueryOptions(kind, id!)),
          ];
          if (kind === "issues" && !detail.resource.projectArchived) {
            const memberPath = `/projects/${detail.resource.projectId}`;
            ready.push(
              client.prefetchQuery({
                queryKey: ["members", memberPath],
                queryFn: ({ signal }) =>
                  api<Member[]>(
                    `${memberPath}/members`,
                    "GET",
                    undefined,
                    signal,
                  ),
              }),
            );
          }
          await Promise.all(ready);
        }),
    );
  }

  if (
    personal?.params.workspaceId &&
    (personal.params.view === "assigned" ||
      personal.params.view === "participating")
  ) {
    const filters = personalTaskFilters(new URLSearchParams(search));
    pending.push(
      client.prefetchInfiniteQuery(
        personalTaskQueryOptions(
          personal.params.workspaceId,
          personal.params.view,
        ),
      ),
    );
    for (const column of personalTaskColumns(filters.status)) {
      if (filters.status === "ACTIVE" && column === "DONE") continue;
      pending.push(
        client.prefetchInfiniteQuery(
          personalTaskQueryOptions(
            personal.params.workspaceId,
            personal.params.view,
            column,
            filters.projectId,
            filters.search,
          ),
        ),
      );
    }
  }

  if (pathname.endsWith("/inbox")) {
    pending.push(client.prefetchInfiniteQuery(notificationQueryOptions()));
    pending.push(client.prefetchQuery(inboxCountQueryOptions()));
    pending.push(client.prefetchQuery(pendingInvitationsQueryOptions()));
  }

  if (pathname === "/spaces" || workspace) {
    pending.push(
      client.prefetchQuery({
        queryKey: ["workspaces"],
        queryFn: ({ signal }) =>
          api<Workspace[]>("/workspaces", "GET", undefined, signal),
      }),
    );
  }

  if (pathname === "/spaces") {
    pending.push(
      client.prefetchQuery({
        queryKey: ["invitations"],
        queryFn: ({ signal }) =>
          api<Invitation[]>("/invitations", "GET", undefined, signal),
      }),
    );
  }

  if (workspace) {
    const { workspaceId } = workspace.params;
    pending.push(
      client.prefetchQuery({
        queryKey: ["projects", workspaceId],
        queryFn: ({ signal }) =>
          api<Project[]>(
            `/workspaces/${workspaceId}/projects`,
            "GET",
            undefined,
            signal,
          ),
      }),
    );
  }

  if (project) {
    const { projectId, workspaceId } = project.params;
    pending.push(
      client
        .prefetchQuery(projectQueryOptions(projectId, workspaceId))
        .then(async () => {
          if (
            pathname.endsWith("/settings") &&
            client.getQueryData(
              projectQueryOptions(projectId, workspaceId).queryKey,
            )?.role === "ADMIN"
          )
            await client.prefetchInfiniteQuery(
              activityQueryOptions("projects", projectId!),
            );
        }),
    );
    pending.push(client.prefetchQuery(issueListQueryOptions(projectId)));
    pending.push(client.prefetchQuery(gitConnectionQueryOptions(projectId!)));
    const memberPath = `/projects/${projectId}`;
    pending.push(
      client.prefetchQuery({
        queryKey: ["members", memberPath],
        queryFn: ({ signal }) =>
          api<Member[]>(`${memberPath}/members`, "GET", undefined, signal),
      }),
    );
  } else if (workspace && pathname.endsWith("/members")) {
    const memberPath = `/workspaces/${workspace.params.workspaceId}`;
    pending.push(
      client.prefetchQuery({
        queryKey: ["members", memberPath],
        queryFn: ({ signal }) =>
          api<Member[]>(`${memberPath}/members`, "GET", undefined, signal),
      }),
    );
  }

  if (issue?.params.issueId) {
    const { issueId } = issue.params;
    pending.push(client.prefetchQuery(issueQueryOptions(issueId)));
    pending.push(client.prefetchQuery(childCoordinationOptions(issueId)));
    pending.push(client.prefetchQuery(taskMembershipQueryOptions(issueId)));
    pending.push(client.prefetchQuery(gitBranchQueryOptions(issueId)));
    pending.push(client.prefetchInfiniteQuery(discussionQueryOptions(issueId)));
    const targetId = Number(new URLSearchParams(search).get("message"));
    if (Number.isSafeInteger(targetId) && targetId > 0)
      pending.push(
        client.prefetchQuery({
          queryKey: ["message-location", issueId, targetId],
          queryFn: ({ signal }) =>
            api<{ target: Message; before: Message[]; after: Message[] }>(
              `/issues/${issueId}/messages/${targetId}`,
              "GET",
              undefined,
              signal,
            ),
        }),
      );
  }

  if (
    workspace &&
    !project &&
    (pathname.endsWith("/settings") || pathname.endsWith("/members"))
  ) {
    pending.push(
      client
        .prefetchQuery({
          queryKey: ["workspaces"],
          queryFn: ({ signal }) =>
            api<Workspace[]>("/workspaces", "GET", undefined, signal),
        })
        .then(async () => {
          const current = client
            .getQueryData<Workspace[]>(["workspaces"])
            ?.find((space) => space.id === workspace.params.workspaceId);
          if (current?.role !== "ADMIN") return;
          if (pathname.endsWith("/settings"))
            await client.prefetchInfiniteQuery(
              activityQueryOptions("workspaces", current.id),
            );
          else
            await client.prefetchQuery({
              queryKey: ["workspace-invitations", current.id],
              queryFn: ({ signal }) =>
                api<Invitation[]>(
                  `/workspaces/${current.id}/invitations`,
                  "GET",
                  undefined,
                  signal,
                ),
            });
        }),
    );
  }

  if (invite) {
    const { token } = invite.params;
    pending.push(
      client.prefetchQuery({
        queryKey: ["invitation-preview", token],
        queryFn: ({ signal }) =>
          api<Invitation>(
            `/invitations/preview/${token}`,
            "GET",
            undefined,
            signal,
          ),
      }),
    );
  }

  // Failed requests remain in the query cache so the destination can show its own error.
  await Promise.all(pending);
  if (
    pathname === "/spaces" &&
    client.getQueryState(["workspaces"])?.status === "success"
  ) {
    const destination = workspaceHome(
      client.getQueryData<Workspace[]>(["workspaces"]) ?? [],
      userId,
    );
    if (destination)
      await client.prefetchQuery(
        workspaceRouteQueryOptions(client, destination, "", userId),
      );
  }
}

export function workspaceRouteQueryOptions(
  client: QueryClient,
  pathname: string,
  search: string,
  userId: string,
) {
  return queryOptions({
    queryKey: ["workspace-route", userId, pathname, search],
    queryFn: async () => {
      await prepareWorkspace(client, pathname, search, userId);
      return true;
    },
    staleTime: 10_000,
    retry: false,
  });
}
