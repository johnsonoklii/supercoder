import { infiniteQueryOptions } from "@tanstack/react-query";
import { api } from "../../shared/api";
import { statuses } from "../../shared/types";
import type { Status } from "../../shared/types";

export type PersonalTaskView = "assigned" | "participating";
export type PersonalTaskStatus = "ACTIVE" | "ALL" | Status;

export interface PersonalTask {
  id: string;
  projectId: string;
  projectName: string;
  projectKey: string;
  number: number;
  title: string;
  status: Status;
  assigneeId: string | null;
  assigneeName: string | null;
  parentId: string | null;
  parentNumber: number | null;
  parentTitle: string | null;
  updatedAt: string;
}

interface PersonalTaskPage {
  items: PersonalTask[];
  hasMore: boolean;
}

export function personalTaskFilters(params: URLSearchParams) {
  const requested = params.get("status") ?? "ALL";
  const status: PersonalTaskStatus =
    requested === "ALL" ||
    requested === "ACTIVE" ||
    Object.hasOwn(statuses, requested)
      ? (requested as PersonalTaskStatus)
      : "ALL";
  return {
    status,
    projectId: params.get("project") ?? "",
    search: (params.get("search") ?? "").slice(0, 200),
  };
}

export function personalTaskColumns(status: PersonalTaskStatus): Status[] {
  return status === "ACTIVE" || status === "ALL"
    ? (Object.keys(statuses) as Status[])
    : [status];
}

export function personalTaskQueryOptions(
  workspaceId: string,
  view: PersonalTaskView,
  status: PersonalTaskStatus = "ALL",
  projectId = "",
  search = "",
) {
  return infiniteQueryOptions({
    queryKey: ["personal-tasks", workspaceId, view, status, projectId, search],
    initialPageParam: 0,
    queryFn: ({ pageParam, signal }) => {
      const params = new URLSearchParams({
        view: view.toUpperCase(),
        status,
        search,
        offset: String(pageParam),
      });
      if (projectId) params.set("projectId", projectId);
      return api<PersonalTaskPage>(
        `/workspaces/${workspaceId}/my-tasks?${params}`,
        "GET",
        undefined,
        signal,
      );
    },
    getNextPageParam: (last, pages) =>
      last.hasMore
        ? pages.reduce((total, page) => total + page.items.length, 0)
        : undefined,
    refetchInterval: 15_000,
  });
}
