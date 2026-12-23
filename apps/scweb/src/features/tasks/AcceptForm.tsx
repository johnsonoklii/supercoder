import type { SubmitEvent } from "react";
import { useQueryClient } from "@tanstack/react-query";
import { api } from "../../shared/api";
import type { Issue } from "../../shared/types";
import { ErrorNotice, Field, Submit } from "../../shared/ui";
import { useAction } from "../../shared/useAction";
import { ActivityFeed } from "../activity/ActivityFeed";
export function AcceptForm({
  issue,
  allDone,
  onDone,
}: {
  issue: Issue;
  allDone: boolean;
  onDone: () => void;
}) {
  const action = useAction();
  const client = useQueryClient();
  async function submit(event: SubmitEvent<HTMLFormElement>) {
    event.preventDefault();
    const note = new FormData(event.currentTarget).get("note");
    await action.run(async () => {
      await api(`/issues/${issue.id}/accept`, "POST", {
        note,
        version: issue.version,
      });
      await Promise.all([
        client.invalidateQueries({ queryKey: ["personal-tasks"] }),
        client.invalidateQueries({ queryKey: ["issue", issue.id] }),
        client.invalidateQueries({ queryKey: ["issues", issue.projectId] }),
      ]);
      onDone();
    });
  }
  return (
    <form onSubmit={submit}>
      <p className="muted">
        验收表示你已确认所有子任务及整体验收标准。子任务完成不会自动完成父任务。
      </p>
      <details className="accept-history">
        <summary>核对任务活动与归档范围</summary>
        <p className="muted">
          已归档子任务不参与完成计数，请核对范围调整原因后再验收。
        </p>
        <ActivityFeed kind="issues" id={issue.id} />
      </details>
      {!allDone && <p className="error">还有子任务未完成，请先完成子任务。</p>}
      <Field label="验收说明">
        <textarea name="note" rows={4} maxLength={2000} required />
      </Field>
      <ErrorNotice error={action.error} />
      <Submit pending={action.pending || !allDone}>确认验收完成</Submit>
    </form>
  );
}
