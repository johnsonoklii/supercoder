import { Outlet } from "react-router-dom";
import { useProject } from "../workspaces/hooks";
import { useWorkspaceNavigation } from "../workspaces/navigation";
import { ErrorNotice, Loading } from "../../shared/ui";
import { TaskNavigationContext } from "./taskNavigation";

export function ProjectTaskLayout() {
  const project = useProject();
  const navigation = useWorkspaceNavigation();
  if (project.isPending) return <Loading />;
  if (project.error || !project.data)
    return <ErrorNotice error={project.error} />;
  return (
    <TaskNavigationContext
      value={{
        openTasks: navigation.toggleNavigation,
        createTask: navigation.createTask,
      }}
    >
      <div className="project-task-layout task-overview-layout">
        <div className="project-task-main">
          <Outlet />
        </div>
      </div>
    </TaskNavigationContext>
  );
}
