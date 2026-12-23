import { infiniteQueryOptions } from "@tanstack/react-query";
import { api } from "../../shared/api";
import type { ActivityRecord } from "./types";

export function activityQueryOptions(
  kind: "issues" | "projects" | "workspaces",
  id: string,
) {
  return infiniteQueryOptions({
    queryKey: ["activities", kind, id],
    initialPageParam: 0,
    queryFn: ({ pageParam, signal }) =>
      api<ActivityRecord[]>(
        `/${kind}/${id}/activities?before=${pageParam}`,
        "GET",
        undefined,
        signal,
      ),
    getNextPageParam: (page) =>
      page.length === 50 ? page.at(-1)?.id : undefined,
    refetchInterval: 10_000,
  });
}
