import { useState } from "react";
import { useQuery, useQueryClient } from "@tanstack/react-query";
import { Link } from "react-router-dom";
import { api } from "../../shared/api";
import { ErrorNotice, Modal } from "../../shared/ui";
import { ConfirmDialog } from "../../shared/ConfirmDialog";
import { BaselineContent, DeliveryForm } from "./CoordinationForms";
import { childCoordinationOptions, refreshCoordination } from "./queries";
import "./coordination.css";

export function TaskCoordination({ issueId }: { issueId: string }) {
  const query = useQuery(childCoordinationOptions(issueId));
  const client = useQueryClient();
  const [modal, setModal] = useState<"baseline" | "adopt" | "delivery" | null>(
    null,
  );
  if (query.error) return <ErrorNotice error={query.error} />;
  const context = query.data;
  if (!context) return null;
  const latest = context.deliveries[0];
  return (
    <section className="context-section task-coordination">
      <h3>主任务协作</h3>
      {context.canOpenRoom ? (
        <Link
          to={`/workspaces/${context.workspaceId}/coordination/${context.rootId}`}
        >
          {context.title} →
        </Link>
      ) : (
        <strong>{context.title}</strong>
      )}
      <p>{context.brief}</p>
      <p className="muted">
        {context.publishedRevision
          ? context.adoptedRevision === context.publishedRevision
            ? `已采用方案 V${context.adoptedRevision}`
            : `方案 V${context.publishedRevision} 已送达，待采用`
          : "等待主任务方案共同确认"}
      </p>
      <div className="coordination-actions">
        {context.baseline && (
          <button className="text-button" onClick={() => setModal("baseline")}>
            查看正式方案
          </button>
        )}
        {context.canDeliver &&
          context.publishedRevision > 0 &&
          context.adoptedRevision !== context.publishedRevision && (
            <button onClick={() => setModal("adopt")}>
              读取并采用 V{context.publishedRevision}
            </button>
          )}
        {context.canDeliver &&
          context.publishedRevision > 0 &&
          context.adoptedRevision === context.publishedRevision && (
            <button onClick={() => setModal("delivery")}>发布交付</button>
          )}
      </div>
      {latest && (
        <div className="coordination-child-result">
          <span className="badge">
            {
              {
                SUBMITTED: "交付待验收",
                ACCEPTED: "交付已通过",
                CHANGES_REQUESTED: "主任务退回修复",
              }[latest.state]
            }{" "}
            · V{latest.revision}
          </span>
          <p>{latest.summary}</p>
          {latest.reviewNote && (
            <p className="coordination-review-note">{latest.reviewNote}</p>
          )}
        </div>
      )}
      {modal === "baseline" && context.baseline && (
        <Modal
          title={`主任务正式方案 V${context.publishedRevision}`}
          onClose={() => setModal(null)}
        >
          <BaselineContent baseline={context.baseline} />
        </Modal>
      )}
      {modal === "delivery" && (
        <Modal title="发布子任务交付" onClose={() => setModal(null)}>
          <DeliveryForm
            issueId={issueId}
            context={context}
            onDone={() => setModal(null)}
          />
        </Modal>
      )}
      {modal === "adopt" && (
        <ConfirmDialog
          title={`采用方案 V${context.publishedRevision}`}
          confirmLabel="已读取，采用该版本"
          description="请先核对正式方案。采用后可推进开发并按该版本交付；这不会启动 Agent 或自动执行代码。"
          onConfirm={async () => {
            await api(`/issues/${issueId}/coordination/adopt`, "POST", {
              revision: context.publishedRevision,
            });
            await refreshCoordination(client);
          }}
          onClose={() => setModal(null)}
        />
      )}
    </section>
  );
}
