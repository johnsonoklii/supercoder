export function getAuthDestination(search: string): string {
  const next = new URLSearchParams(search).get("next");
  if (
    next === "/spaces" ||
    next?.startsWith("/invite/") ||
    next?.startsWith("/workspaces/")
  )
    return next;
  return "/spaces";
}
