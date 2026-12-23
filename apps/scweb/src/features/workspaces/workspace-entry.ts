import type { Workspace } from "../../shared/types";

export function workspaceHome(
  workspaces: Workspace[],
  userId: string,
): string | null {
  let preferredId: string | null = null;
  try {
    preferredId = localStorage.getItem(`supercoder:last-space:v1:${userId}`);
  } catch {
    preferredId = null;
  }
  const selected =
    workspaces.find((workspace) => workspace.id === preferredId) ??
    workspaces[0];
  return selected ? `/workspaces/${selected.id}/projects` : null;
}
