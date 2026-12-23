import { useState } from "react";
import { useQuery, useQueryClient } from "@tanstack/react-query";
import { Link, useParams, useSearchParams } from "react-router-dom";
import {
  ArrowLeft,
  Network,
  Plus,
  MessageSquare,
  FileText,
  PackageCheck,
  History,
  PanelLeftOpen,
} from "lucide-react";
import { api } from "../../shared/api";
import { useProfile } from "../../shared/session";
import { Empty, ErrorNotice, Loading, Modal } from "../../shared/ui";
import { ConfirmDialog } from "../../shared/ConfirmDialog";
import { formatDate } from "../../shared/date";
import { coordinationRoomOptions, refreshCoordination } from "./queries";
import type { CoordinationRoom, CoordinationLink, Delivery } from "./queries";
import {
  BaselineContent,
  BaselineForm,
  RequestTaskForm,
} from "./CoordinationForms";
import { CoordinationDiscussion } from "./CoordinationDiscussion";
import "./coordination.css";
import { useWorkspaceNavigation } from "../workspaces/navigation";
import { CoordinationStatusForm } from "./CoordinationStatusForm";
import { CoordinationContextPanel } from "./CoordinationContextPanel";

const tabs = {
  discussion: "共同会话",
  baseline: "协作方案",
  tasks: "开发子任务",
  deliveries: "交付验收",
  activity: "活动",
} as const;
type Tab = keyof typeof tabs;
const tabIcons = {
  discussion: MessageSquare,
  baseline: FileText,
  tasks: Network,
  deliveries: PackageCheck,
  activity: History,
};

export function CoordinationRoomPage() {
  const { rootId, workspaceId } = useParams();
  const query = useQuery(coordinationRoomOptions(rootId));
  if (query.isPending) return <Loading />;
  if (query.error || !query.data) return <ErrorNotice error={query.error} />;
  if (query.data.workspaceId !== workspaceId)
    return <ErrorNotice error={new Error("协调任务不属于当前工作空间")} />;
  return <Room key={query.data.id} room={query.data} />;
}

function Room({ room }: { room: CoordinationRoom }) {
  const { toggleNavigation } = useWorkspaceNavigation();
  const client = useQueryClient();
  const profile = useProfile();
  const [searchParams, setSearchParams] = useSearchParams();
  const requestedTab = searchParams.get("tab");
  const tab: Tab =
    requestedTab && Object.hasOwn(tabs, requestedTab)
      ? (requestedTab as Tab)
      : "discussion";
  function setTab(next: Tab) {
    setSearchParams(
      (previous) => {
        const updated = new URLSearchParams(previous);
        updated.set("tab", next);
        return updated;
      },
      { replace: true },
    );
  }
  const [modal, setModal] = useState<
    "request" | "baseline" | "finish" | "publish" | "confirm" | "status" | null
  >(null);
  const [cancelling, setCancelling] = useState<CoordinationLink | null>(null);
  const [reviewing, setReviewing] = useState<{
    delivery: Delivery;
    accepted: boolean;
  } | null>(null);
  const closed = room.status === "DONE";
  const latest = room.baselines[0];
  const required = room.requiredConfirmers;
  const allConfirmed =
    !!latest &&
    required.every((member) => latest.confirmedBy.includes(member.id));
  const canConfirm =
    !closed &&
    !!latest &&
    required.some((member) => member.id === profile.id) &&
    !latest.confirmedBy.includes(profile.id);
  const active = room.links.filter((link) => link.state === "ACCEPTED");
  const isLatestDeliveryAccepted = (linkId: string) => {
    const value = room.deliveries.find(
      (delivery) => delivery.linkId === linkId,
    );
    return (
      value?.state === "ACCEPTED" && value.revision === room.publishedRevision
    );
  };
  const canFinish =
    room.publishedRevision > 0 &&
    room.publishedRevision === room.revision &&
    active.length > 0 &&
    active.every(
      (link) =>
        link.eligible &&
        link.adoptedRevision === room.publishedRevision &&
        isLatestDeliveryAccepted(link.id),
    ) &&
    !room.links.some((link) => link.state === "PENDING");
  async function command(operation: string, body: unknown) {
    await api(`/coordination/${room.id}/${operation}`, "POST", body);
    await refreshCoordination(client);
  }

  return (
    <div className="coordination-room">
      <section className="conversation">
        <header className="room-heading">
          <button
            className="icon"
            aria-label="展开侧边导航"
            title="展开或收起侧边导航"
            onClick={toggleNavigation}
          >
            <PanelLeftOpen size={17} />
          </button>
          <Link
            to={`/workspaces/${room.workspaceId}/coordination`}
            className="room-back"
            aria-label="返回跨项目协作"
          >
            <ArrowLeft size={17} />
          </Link>
          <h1>{room.title}</h1>
          <span className="badge">协调任务</span>
          <nav className="room-tabs" aria-label="协调任务内容">
            {Object.entries(tabs).map(([key, label]) => {
              const Icon = tabIcons[key as Tab];
              return (
                <button
                  key={key}
                  aria-pressed={tab === key}
                  aria-label={label}
                  title={label}
                  className={tab === key ? "active" : ""}
                  onClick={() => setTab(key as Tab)}
                >
                  <Icon size={15} />
                  <span>{label}</span>
                </button>
              );
            })}
          </nav>
        </header>
        <div hidden={tab !== "discussion"} className="coordination-discussion">
          <CoordinationDiscussion rootId={room.id} closed={closed} />
        </div>
        {tab === "baseline" && (
          <div className="coordination-body">
            <div className="coordination-section-heading">
              <h2>共同方案</h2>
              {room.manager && !closed && (
                <button
                  className="primary"
                  onClick={() => setModal("baseline")}
                >
                  编写新版本
                </button>
              )}
            </div>
            {!latest ? (
              <Empty title="先完成任务拆分，再对齐共同方案">
                <p>需求、接口、交付范围和验收标准在确认后同步给子任务。</p>
              </Empty>
            ) : (
              <>
                <div className="coordination-card">
                  <div className="coordination-section-heading">
                    <h3>
                      {room.publishedRevision === latest.baseline.revision
                        ? "当前正式方案"
                        : "当前待确认版本"}{" "}
                      V{latest.baseline.revision}
                    </h3>
                    <span className="badge">
                      {room.publishedRevision === latest.baseline.revision
                        ? "已确认并同步"
                        : "待负责人共同确认"}
                    </span>
                  </div>
                  <BaselineContent baseline={latest.baseline} />
                  <div className="coordination-confirmers">
                    {required.map((member) => (
                      <span
                        key={member.id}
                        className={`badge ${latest.confirmedBy.includes(member.id) ? "coordination-confirmed" : ""}`}
                      >
                        {member.displayName} ·{" "}
                        {latest.confirmedBy.includes(member.id)
                          ? "已确认"
                          : "待确认"}
                      </span>
                    ))}
                  </div>
                  <div className="coordination-actions">
                    {canConfirm && (
                      <button
                        className="primary"
                        onClick={() => setModal("confirm")}
                      >
                        确认方案 V{room.revision}
                      </button>
                    )}
                    {room.manager &&
                      !closed &&
                      room.publishedRevision !== room.revision && (
                        <button
                          className="primary"
                          disabled={!allConfirmed}
                          onClick={() => setModal("publish")}
                        >
                          确认并同步至子任务
                        </button>
                      )}
                  </div>
                </div>
                {room.baselines.slice(1).map((version) => (
                  <details
                    key={version.baseline.id}
                    className="coordination-card"
                  >
                    <summary>
                      历史方案 V{version.baseline.revision} ·{" "}
                      {formatDate(version.baseline.createdAt)}
                    </summary>
                    <BaselineContent baseline={version.baseline} />
                  </details>
                ))}
              </>
            )}
          </div>
        )}
        {tab === "tasks" && (
          <div className="coordination-body">
            <div className="coordination-section-heading">
              <h2>开发子任务 · {active.length}</h2>
              {room.manager && !closed && (
                <button
                  className="primary"
                  disabled={room.revision > 0}
                  title={
                    room.revision
                      ? "任务结构已进入方案确认，新增范围请另建协调任务"
                      : undefined
                  }
                  onClick={() => setModal("request")}
                >
                  <Plus size={15} />
                  邀请项目协作
                </button>
              )}
            </div>
            {!room.links.length && (
              <Empty title="由人确定分工，邀请对应项目负责人">
                <p>
                  目标负责人接受后，新建或关联独立开发任务，不自动共享子任务内部会话。
                </p>
              </Empty>
            )}
            {room.links.map((link) => (
              <article className="coordination-card" key={link.id}>
                <div className="coordination-section-heading">
                  <h3>{link.title}</h3>
                  <span className="badge">
                    {
                      {
                        PENDING: "待接受",
                        ACCEPTED: "已接受",
                        REJECTED: "已拒绝",
                        CANCELLED: "已取消",
                      }[link.state]
                    }
                  </span>
                </div>
                <p className="muted">
                  {link.projectName} · {link.ownerName}
                  {link.childNumber
                    ? ` · ${link.projectKey}-${link.childNumber}`
                    : ""}
                </p>
                <p>{link.brief}</p>
                {link.state === "ACCEPTED" && (
                  <p className={link.eligible ? "muted" : "error"}>
                    {!link.eligible
                      ? "负责人权限已失效，需处理协作关系"
                      : link.adoptedRevision === room.publishedRevision &&
                          room.publishedRevision > 0
                        ? `已采用方案 V${link.adoptedRevision}`
                        : room.publishedRevision
                          ? `方案 V${room.publishedRevision} 已送达，待负责人采用`
                          : "等待共同方案确认"}
                  </p>
                )}
                <div className="coordination-actions">
                  {link.accessible && link.childId && (
                    <Link
                      className="text-button"
                      to={`/workspaces/${room.workspaceId}/projects/${link.projectId}/issues/${link.childId}`}
                    >
                      进入开发子任务 →
                    </Link>
                  )}
                  {!link.accessible && link.state === "ACCEPTED" && (
                    <small className="muted">
                      子任务内部会话与代码按项目独立授权
                    </small>
                  )}
                  {room.manager &&
                    !closed &&
                    ["PENDING", "ACCEPTED"].includes(link.state) && (
                      <button
                        className="text-button danger"
                        onClick={() => setCancelling(link)}
                      >
                        取消协作
                      </button>
                    )}
                </div>
              </article>
            ))}
          </div>
        )}
        {tab === "deliveries" && (
          <div className="coordination-body">
            <div className="coordination-section-heading">
              <h2>子任务交付与整体验收</h2>
              {room.manager && !closed && (
                <button
                  className="primary"
                  disabled={!canFinish}
                  onClick={() => setModal("finish")}
                >
                  整体验收完成
                </button>
              )}
            </div>
            {!room.deliveries.length && (
              <Empty title="等待子任务发布交付">
                <p>交付应包含确定的提交 SHA、测试结果与风险。</p>
              </Empty>
            )}
            {room.deliveries.map((delivery) => {
              const link = room.links.find(
                (value) => value.id === delivery.linkId,
              );
              const isLatest =
                room.deliveries.find(
                  (value) => value.linkId === delivery.linkId,
                )?.id === delivery.id;
              return (
                <article className="coordination-card" key={delivery.id}>
                  <div className="coordination-section-heading">
                    <h3>
                      {link?.title} · V{delivery.revision}
                    </h3>
                    <span className="badge">
                      {delivery.revision !== room.publishedRevision
                        ? "旧方案交付"
                        : !isLatest
                          ? "历史交付"
                          : {
                              SUBMITTED: "待验收",
                              ACCEPTED: "已通过",
                              CHANGES_REQUESTED: "待修复",
                            }[delivery.state]}
                    </span>
                  </div>
                  <p>{delivery.summary}</p>
                  <p className="code">提交 {delivery.commitSha}</p>
                  <h4>测试与风险</h4>
                  <p>{delivery.testReport}</p>
                  {delivery.reviewNote && (
                    <p className="coordination-review-note">
                      处理意见：{delivery.reviewNote}
                    </p>
                  )}
                  {room.manager &&
                    !closed &&
                    isLatest &&
                    delivery.state === "SUBMITTED" &&
                    delivery.revision === room.publishedRevision && (
                      <div className="coordination-actions">
                        <button
                          onClick={() =>
                            setReviewing({ delivery, accepted: true })
                          }
                        >
                          验收此交付
                        </button>
                        <button
                          className="danger"
                          onClick={() =>
                            setReviewing({ delivery, accepted: false })
                          }
                        >
                          退回修复
                        </button>
                      </div>
                    )}
                </article>
              );
            })}
          </div>
        )}
        {tab === "activity" && (
          <div className="coordination-body">
            <h2>协作活动</h2>
            {room.events.map((event) => (
              <article className="coordination-event" key={event.id}>
                <strong>{event.actorName}</strong>
                <time>{formatDate(event.createdAt)}</time>
                <p>{event.detail}</p>
              </article>
            ))}
          </div>
        )}
      </section>
      <CoordinationContextPanel
        room={room}
        onStatus={() => setModal("status")}
        onNavigate={setTab}
      />
      {modal === "status" && (
        <Modal
          title={closed ? "重新打开协调任务" : "修改任务状态"}
          onClose={() => setModal(null)}
        >
          <CoordinationStatusForm room={room} onDone={() => setModal(null)} />
        </Modal>
      )}
      {modal === "request" && (
        <Modal title="邀请项目协作" onClose={() => setModal(null)}>
          <RequestTaskForm room={room} onDone={() => setModal(null)} />
        </Modal>
      )}
      {modal === "baseline" && (
        <Modal title="编写共同方案" onClose={() => setModal(null)}>
          <BaselineForm room={room} onDone={() => setModal(null)} />
        </Modal>
      )}
      {modal === "confirm" && (
        <ConfirmDialog
          title={`确认方案 V${room.revision}`}
          confirmLabel="确认本版本约定"
          description="请核对当前需求、接口、交付责任和验收标准。此确认将记录你的身份及对应方案版本。"
          onConfirm={() => command("confirm", { revision: room.revision })}
          onClose={() => setModal(null)}
        />
      )}
      {modal === "publish" && (
        <ConfirmDialog
          title="确认并同步方案"
          confirmLabel="同步至全部子任务"
          description={`方案 V${room.revision} 将作为正式协作依据。原交付不自动适用于新版本，子任务负责人需明确采用。`}
          onConfirm={() => command("publish", { revision: room.revision })}
          onClose={() => setModal(null)}
        />
      )}
      {modal === "finish" && (
        <ConfirmDialog
          title="整体验收完成"
          confirmLabel="确认整体验收"
          description="请确认所有子任务的最新交付和完整业务链路已由人验证。完成后共同会话只读。"
          reason={{ required: true, label: "整体验收结论" }}
          onConfirm={(note) =>
            command("finish", {
              revision: room.publishedRevision,
              taskVersion: room.taskVersion,
              note,
            })
          }
          onClose={() => setModal(null)}
        />
      )}
      {cancelling && (
        <ConfirmDialog
          title="取消协作关系"
          confirmLabel="确认取消"
          danger
          description="子任务和历史交付保留，取消负责人对主群的协作访问。已有方案将进入新一轮确认，其余子任务需重新采用。"
          reason={{ required: true, label: "取消原因" }}
          onConfirm={(reason) =>
            command(`links/${cancelling.id}/cancel`, { reason })
          }
          onClose={() => setCancelling(null)}
        />
      )}
      {reviewing && (
        <ConfirmDialog
          title={reviewing.accepted ? "验收子任务交付" : "退回子任务修复"}
          confirmLabel={reviewing.accepted ? "确认通过" : "退回修复"}
          description="意见会同步至主任务及对应子任务，原交付保留。"
          reason={{ required: true, label: "处理意见" }}
          onConfirm={(note) =>
            command(`deliveries/${reviewing.delivery.id}/review`, {
              revision: room.publishedRevision,
              accepted: reviewing.accepted,
              note,
            })
          }
          onClose={() => setReviewing(null)}
        />
      )}
    </div>
  );
}
