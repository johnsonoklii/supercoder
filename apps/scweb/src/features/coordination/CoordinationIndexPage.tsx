import { useState } from "react";
import { useQuery } from "@tanstack/react-query";
import { Link } from "react-router-dom";
import { Network, ArrowUpRight } from "lucide-react";
import { PageLayout } from "../workspaces/PageLayout";
import { useWorkspace } from "../workspaces/hooks";
import { Empty, ErrorNotice, Loading, Modal } from "../../shared/ui";
import { ConfirmDialog } from "../../shared/ConfirmDialog";
import { api } from "../../shared/api";
import { useQueryClient } from "@tanstack/react-query";
import { coordinationIndexOptions, refreshCoordination } from "./queries";
import type { Invitation } from "./queries";
import { AcceptInvitationForm } from "./CoordinationForms";
import "./coordination.css";

export function CoordinationIndexPage() {
  const workspace = useWorkspace();
  const query = useQuery(coordinationIndexOptions(workspace.id));
  const client = useQueryClient();
  const [accepting, setAccepting] = useState<Invitation | null>(null);
  const [rejecting, setRejecting] = useState<Invitation | null>(null);
  return (
    <PageLayout
      title="跨项目协作"
      context={workspace.name}
      className="coordination-index"
    >
      <ErrorNotice error={query.error} />
      {query.isPending ? (
        <Loading />
      ) : (
        !query.error && (
          <>
            {!!query.data?.invitations.length && (
              <section className="coordination-invitations">
                <h2>待接受的协作邀请</h2>
                {query.data.invitations.map((invitation) => (
                  <article className="coordination-card" key={invitation.id}>
                    <span className="muted">
                      {invitation.rootTitle} → {invitation.projectName}
                    </span>
                    <h3>{invitation.title}</h3>
                    <p>{invitation.brief}</p>
                    <div className="coordination-actions">
                      <button
                        className="primary"
                        onClick={() => setAccepting(invitation)}
                      >
                        接受邀请
                      </button>
                      <button onClick={() => setRejecting(invitation)}>
                        拒绝
                      </button>
                    </div>
                  </article>
                ))}
              </section>
            )}
            <section>
              <h2>我参与的协调任务</h2>
              {query.data?.rooms.length ? (
                <div className="coordination-grid">
                  {query.data.rooms.map((room) => (
                    <Link
                      className="coordination-card coordination-room-link"
                      key={room.id}
                      to={`/workspaces/${workspace.id}/coordination/${room.id}`}
                    >
                      <span className="muted">
                        {room.projectName} · {room.projectKey}-{room.number}
                      </span>
                      <h3>
                        <Network size={17} />
                        {room.title}
                        <ArrowUpRight size={15} />
                      </h3>
                      <span className="badge">
                        {room.status === "DONE"
                          ? "已完成验收"
                          : room.publishedRevision
                            ? `已同步方案 V${room.publishedRevision}`
                            : "待对齐"}
                      </span>
                    </Link>
                  ))}
                </div>
              ) : (
                <Empty title="还没有参与跨项目协作">
                  <p>在项目中创建“协调任务”，邀请不同项目负责人共同推进。</p>
                </Empty>
              )}
            </section>
          </>
        )
      )}
      {accepting && (
        <Modal title="接受跨项目协作" onClose={() => setAccepting(null)}>
          <AcceptInvitationForm
            requestId={accepting.id}
            onDone={() => setAccepting(null)}
          />
        </Modal>
      )}
      {rejecting && (
        <ConfirmDialog
          title="拒绝协作邀请"
          confirmLabel="确认拒绝"
          description={rejecting.title}
          reason={{ required: true, label: "拒绝原因" }}
          onConfirm={async (reason) => {
            await api(`/coordination-requests/${rejecting.id}/reject`, "POST", {
              reason,
            });
            await refreshCoordination(client);
          }}
          onClose={() => setRejecting(null)}
        />
      )}
    </PageLayout>
  );
}
