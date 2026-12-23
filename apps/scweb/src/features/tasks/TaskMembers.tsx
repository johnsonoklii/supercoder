import { useState } from "react";
import type { SubmitEvent } from "react";
import { useQuery, useQueryClient } from "@tanstack/react-query";
import { Link } from "react-router-dom";
import { Users } from "lucide-react";
import { api } from "../../shared/api";
import type { Issue, Member, TaskMembership } from "../../shared/types";
import {
  Avatar,
  ErrorNotice,
  Field,
  Loading,
  Modal,
  Submit,
} from "../../shared/ui";
import { useAction } from "../../shared/useAction";
import { ConfirmDialog } from "../../shared/ConfirmDialog";

export function TaskMembers({
  issue,
  membership,
  base,
}: {
  issue: Issue;
  membership?: TaskMembership;
  base: string;
}) {
  const [managing, setManaging] = useState(false);
  return (
    <section className="context-section">
      <div className="task-members-heading">
        <h3>
          任务成员{" "}
          <span className="badge">{membership?.members.length ?? 0}</span>
        </h3>
        {membership?.canManage && (
          <button className="text-button" onClick={() => setManaging(true)}>
            <Users size={14} /> 管理成员
          </button>
        )}
      </div>
      <div className="participant-list">
        {membership?.members.map((member) => (
          <span
            key={member.id}
            title={`${member.displayName} · ${member.email}`}
          >
            <Avatar name={member.displayName} />
          </span>
        ))}
      </div>
      <small>任务成员与项目管理员可访问全部历史讨论。</small>
      {issue.parentId && (
        <small className="task-members-inherited">
          成员继承自<Link to={`${base}/issues/${issue.parentId}`}>父任务</Link>
          ，调整会影响同组父子任务。
        </small>
      )}
      {managing && membership && (
        <Modal title="管理任务成员" onClose={() => setManaging(false)}>
          <ManageTaskMembers issue={issue} membership={membership} />
        </Modal>
      )}
    </section>
  );
}

function ManageTaskMembers({
  issue,
  membership,
}: {
  issue: Issue;
  membership: TaskMembership;
}) {
  const client = useQueryClient();
  const action = useAction();
  const [removing, setRemoving] = useState<{
    id: string;
    displayName: string;
  } | null>(null);
  const projectMembers = useQuery({
    queryKey: ["members", `/projects/${issue.projectId}`],
    queryFn: ({ signal }) =>
      api<Member[]>(
        `/projects/${issue.projectId}/members`,
        "GET",
        undefined,
        signal,
      ),
  });
  const available =
    projectMembers.data?.filter(
      (member) =>
        !membership.members.some((current) => current.id === member.id),
    ) ?? [];

  async function refresh() {
    await Promise.all([
      client.invalidateQueries({ queryKey: ["personal-tasks"] }),
      client.invalidateQueries({ queryKey: ["task-members"] }),
      client.invalidateQueries({ queryKey: ["issues", issue.projectId] }),
      client.invalidateQueries({ queryKey: ["projects"] }),
      client.invalidateQueries({ queryKey: ["issue"] }),
      client.invalidateQueries({ queryKey: ["messages"] }),
    ]);
  }

  async function add(event: SubmitEvent<HTMLFormElement>) {
    event.preventDefault();
    const userId = new FormData(event.currentTarget).get("userId");
    await action.run(async () => {
      await api(`/issues/${issue.id}/members`, "POST", { userId });
      await refresh();
    });
  }

  async function remove(userId: string) {
    await api(`/issues/${issue.id}/members/${userId}`, "DELETE");
    await refresh();
  }

  return (
    <div className="task-members-dialog">
      <p className="muted">
        父任务和子任务共用成员。新成员可阅读已有讨论；移除负责人前，请先在对应任务中转交职责。
      </p>
      <ErrorNotice error={projectMembers.error || action.error} />
      <div className="task-members-list">
        {membership.members.map((member) => (
          <div className="task-member-row" key={member.id}>
            <Avatar name={member.displayName} />
            <div>
              <strong>{member.displayName}</strong>
              <small>{member.email}</small>
            </div>
            <button
              className="text-button danger"
              disabled={action.pending}
              onClick={() => setRemoving(member)}
              aria-label={`移除${member.displayName}`}
            >
              移除
            </button>
          </div>
        ))}
      </div>
      {removing && (
        <ConfirmDialog
          title="移除任务成员"
          confirmLabel="确认移除"
          danger
          description={`将 ${removing.displayName} 移出此任务及其父子任务？移除后将失去访问权，项目管理员仍可访问。`}
          onConfirm={() => remove(removing.id)}
          onClose={() => setRemoving(null)}
        />
      )}
      {projectMembers.isPending ? (
        <Loading />
      ) : (
        !projectMembers.error &&
        (available.length ? (
          <form onSubmit={add}>
            <Field label="添加项目成员">
              <select name="userId" required>
                {available.map((member) => (
                  <option key={member.id} value={member.id}>
                    {member.displayName} · {member.email}
                  </option>
                ))}
              </select>
            </Field>
            <div className="form-actions">
              <Submit pending={action.pending}>添加到任务</Submit>
            </div>
          </form>
        ) : (
          <p className="muted">项目成员均已加入。新增伙伴请先添加到项目。</p>
        ))
      )}
    </div>
  );
}
