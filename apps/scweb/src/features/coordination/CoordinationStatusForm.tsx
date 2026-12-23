import { useState } from "react";
import type { SubmitEvent } from "react";
import { useQueryClient } from "@tanstack/react-query";
import { api, ApiError } from "../../shared/api";
import { statuses } from "../../shared/types";
import { ErrorNotice, Field, Submit } from "../../shared/ui";
import { useAction } from "../../shared/useAction";
import { coordinationRoomOptions, refreshCoordination } from "./queries";
import type { CoordinationRoom } from "./queries";

export function CoordinationStatusForm({
  room,
  onDone,
}: {
  room: CoordinationRoom;
  onDone: () => void;
}) {
  const client = useQueryClient();
  const action = useAction();
  const [version, setVersion] = useState(room.taskVersion);
  async function submit(event: SubmitEvent<HTMLFormElement>) {
    event.preventDefault();
    const status = new FormData(event.currentTarget).get("status");
    await action.run(async () => {
      await api(`/coordination/${room.id}/status`, "POST", {
        status,
        taskVersion: version,
      });
      await refreshCoordination(client);
      onDone();
    });
  }
  return (
    <form onSubmit={submit}>
      <p className="muted">
        {room.status === "DONE"
          ? "重新打开会清除本次整体验收结论并恢复共同会话，原方案与交付历史保留；后续仍需再次明确验收。"
          : "由任务负责人（未指定时为创建人）或所属项目管理员修改。整体完成请使用交付验收中的整体验收操作。"}
      </p>
      <Field label="任务状态">
        <select
          name="status"
          defaultValue={room.status === "DONE" ? "IN_PROGRESS" : room.status}
          disabled={action.pending}
        >
          {Object.entries(statuses)
            .filter(([value]) => value !== "DONE")
            .map(([value, label]) => (
              <option key={value} value={value}>
                {label}
              </option>
            ))}
        </select>
      </Field>
      <ErrorNotice error={action.error} />
      {action.error instanceof ApiError && action.error.status === 409 && (
        <button
          type="button"
          disabled={action.pending}
          onClick={() =>
            void action.run(async () => {
              const latest = await client.fetchQuery({
                ...coordinationRoomOptions(room.id),
                staleTime: 0,
              });
              setVersion(latest.taskVersion);
            })
          }
        >
          读取最新状态，核对后再保存
        </button>
      )}
      <div className="form-actions">
        <Submit pending={action.pending}>
          {room.status === "DONE" ? "确认重新打开" : "保存状态"}
        </Submit>
      </div>
    </form>
  );
}
