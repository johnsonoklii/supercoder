import { useQuery, useQueryClient } from "@tanstack/react-query";
import { Link } from "react-router-dom";
import { api } from "../../shared/api";
import { ErrorNotice } from "../../shared/ui";
import { useAction } from "../../shared/useAction";
import { coordinationNoticesOptions } from "./queries";
import type { CoordinationNotice } from "./queries";
import "./coordination.css";

function noticeLink(notice: CoordinationNotice) {
  const base = `/workspaces/${notice.workspaceId}`;
  if (notice.destination === "INVITATION")
    return { to: `${base}/coordination`, label: "查看待接受邀请 →" };
  if (notice.destination === "TASK" && notice.projectId && notice.issueId)
    return {
      to: `${base}/projects/${notice.projectId}/issues/${notice.issueId}`,
      label: "查看子任务与修复意见 →",
    };
  const tab =
    notice.destination === "BASELINE"
      ? "baseline"
      : notice.destination === "DELIVERIES"
        ? "deliveries"
        : "activity";
  return {
    to: `${base}/coordination/${notice.rootId}?tab=${tab}`,
    label:
      notice.destination === "BASELINE"
        ? "查看协作方案 →"
        : notice.destination === "DELIVERIES"
          ? "查看交付验收 →"
          : "查看协作活动 →",
  };
}

export function CoordinationInbox() {
  const query = useQuery(coordinationNoticesOptions());
  const client = useQueryClient();
  const action = useAction();
  if (query.error) return <ErrorNotice error={query.error} />;
  if (!query.data?.length) return null;
  return (
    <section className="coordination-inbox">
      <h2>跨项目协作提醒</h2>
      <ErrorNotice error={action.error} />
      {query.data.map((notice) => {
        const destination = noticeLink(notice);
        return (
          <article className="coordination-notice" key={notice.id}>
            <div>
              <strong>{notice.title}</strong>
              <p>{notice.detail}</p>
              <Link to={destination.to}>{destination.label}</Link>
            </div>
            <button
              className="text-button"
              disabled={action.pending}
              onClick={() =>
                void action.run(async () => {
                  await api(`/coordination-notices/${notice.id}/read`, "POST");
                  await client.invalidateQueries({
                    queryKey: ["coordination-notices"],
                  });
                })
              }
            >
              标为已读
            </button>
          </article>
        );
      })}
    </section>
  );
}
