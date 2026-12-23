import { PanelLeftOpen } from "lucide-react";
import { useTaskNavigation } from "./taskNavigation";

export function TaskRailToggle() {
  const { openTasks } = useTaskNavigation();
  return (
    <button
      className="icon task-rail-toggle"
      onClick={openTasks}
      aria-label="展开项目任务栏"
      title="项目任务"
    >
      <PanelLeftOpen size={18} />
    </button>
  );
}
