import { createContext, useContext } from "react";
import type { Status } from "../../shared/types";

export const WorkspaceNavigationContext = createContext<{
  toggleNavigation: () => void;
  createTask: (status?: Status) => void;
} | null>(null);

export const WorkspaceTransitionContext = createContext({
  pending: false,
  changingPage: false,
});

export function useWorkspaceNavigation() {
  const navigation = useContext(WorkspaceNavigationContext);
  if (!navigation) throw new Error("工作空间导航尚未就绪");
  return navigation;
}
