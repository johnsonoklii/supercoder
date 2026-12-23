import { createContext, useContext } from "react";
import type { Status } from "../../shared/types";

export const TaskNavigationContext = createContext<{
  openTasks: () => void;
  createTask: (status?: Status) => void;
} | null>(null);

export function useTaskNavigation() {
  const navigation = useContext(TaskNavigationContext);
  if (!navigation) throw new Error("任务导航尚未就绪");
  return navigation;
}
