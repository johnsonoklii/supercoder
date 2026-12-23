import { useState } from "react";
import { FolderKanban } from "lucide-react";
import type { Issue, Project, Status } from "../../shared/types";
import { useProfile } from "../../shared/session";
import { Modal } from "../../shared/ui";
import { IssueForm } from "./IssueForm";

export function PersonalTaskCreateDialog({
  projects,
  projectId,
  status,
  onClose,
  onCreated,
}: {
  projects: Project[];
  projectId: string;
  status: Status;
  onClose: () => void;
  onCreated: (issue: Issue) => void;
}) {
  const profile = useProfile();
  const [selectedId, setSelectedId] = useState(
    projectId || (projects.length === 1 ? (projects[0]?.id ?? "") : ""),
  );
  const selected = projects.find((project) => project.id === selectedId);
  return (
    <Modal title="创建任务" onClose={onClose}>
      {selected ? (
        <div className="personal-task-create">
          <div className="personal-task-create-project">
            <span>
              <FolderKanban size={16} />
              {selected.name}
            </span>
            {projects.length > 1 && (
              <button className="text-button" onClick={() => setSelectedId("")}>
                重新选择项目
              </button>
            )}
          </div>
          <IssueForm
            key={selected.id}
            project={selected}
            initialStatus={status}
            initialAssigneeId={profile.id}
            onDone={onCreated}
          />
        </div>
      ) : (
        <div className="personal-task-project-picker">
          <p className="muted">选择这个任务所属的项目</p>
          {projects.map((project) => (
            <button key={project.id} onClick={() => setSelectedId(project.id)}>
              <FolderKanban size={18} />
              <span>{project.name}</span>
              <small>{project.projectKey}</small>
            </button>
          ))}
        </div>
      )}
    </Modal>
  );
}
