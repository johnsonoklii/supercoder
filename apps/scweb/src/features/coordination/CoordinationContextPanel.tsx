import { Link } from "react-router-dom";
import {
  ArrowUpRight,
  ChevronRight,
  FileText,
  Network,
  PackageCheck,
  RotateCcw,
} from "lucide-react";
import { Avatar } from "../../shared/ui";
import { statuses } from "../../shared/types";
import { taskStatusIcons } from "../tasks/task-status";
import type { CoordinationRoom } from "./queries";

export function CoordinationContextPanel({
  room,
  onStatus,
  onNavigate,
}: {
  room: CoordinationRoom;
  onStatus: () => void;
  onNavigate: (tab: "baseline" | "tasks" | "deliveries") => void;
}) {
  const closed = room.status === "DONE";
  const StatusIcon = taskStatusIcons[room.status];
  const owner = room.requiredConfirmers.find(
    (member) => member.id === room.ownerId,
  );
  const active = room.links.filter((link) => link.state === "ACCEPTED");
  const adopted = active.filter(
    (link) =>
      room.publishedRevision > 0 &&
      link.adoptedRevision === room.publishedRevision,
  ).length;
  const accepted = active.filter((link) => {
    const latest = room.deliveries.find(
      (delivery) => delivery.linkId === link.id,
    );
    return (
      latest?.state === "ACCEPTED" && latest.revision === room.publishedRevision
    );
  }).length;
  const progress = active.length
    ? Math.round((accepted / active.length) * 100)
    : 0;
  const pending = room.revision > room.publishedRevision;
  const taskKey = `${room.projectKey}-${room.number}`;
  return (
    <aside
      className="context-panel coordination-context"
      aria-label="协调任务概览"
    >
      <header>
        <h2>任务概览</h2>
        {room.manager ? (
          <Link
            className="coordination-context-key"
            to={`/workspaces/${room.workspaceId}/projects/${room.projectId}/tasks`}
            title="返回所属项目"
            aria-label="返回所属项目"
          >
            {taskKey}
            <ArrowUpRight size={13} />
          </Link>
        ) : (
          <span className="coordination-context-key">{taskKey}</span>
        )}
      </header>
      <div className="coordination-properties">
        <div className="coordination-property">
          <span className="coordination-property-label">状态</span>
          <div className="coordination-property-value">
            {room.manager && !closed ? (
              <button
                className={`coordination-status-value status-${room.status}`}
                aria-label="修改任务状态"
                title="修改任务状态"
                onClick={onStatus}
              >
                <StatusIcon size={14} />
                {statuses[room.status]}
                <ChevronRight size={13} />
              </button>
            ) : (
              <span
                className={`coordination-status-value status-${room.status}`}
              >
                <StatusIcon size={14} />
                {closed ? "已验收" : statuses[room.status]}
              </span>
            )}
            {room.manager && closed && (
              <button
                className="coordination-reopen"
                onClick={onStatus}
                title="重新打开任务"
                aria-label="重新打开任务"
              >
                <RotateCcw size={14} />
              </button>
            )}
          </div>
        </div>
        <div className="coordination-property">
          <span className="coordination-property-label">负责人</span>
          <span
            className="coordination-property-value coordination-owner"
            title={owner?.displayName}
          >
            {owner && <Avatar name={owner.displayName} />}
            <span>{owner?.displayName ?? "未指定"}</span>
          </span>
        </div>
      </div>
      <section
        className="coordination-context-section"
        aria-label="协作方案概况"
      >
        <h3>协作方案</h3>
        <button
          className="coordination-context-card"
          onClick={() => onNavigate("baseline")}
          aria-label="查看协作方案"
        >
          <span className="coordination-context-symbol">
            <FileText size={18} />
          </span>
          <span className="coordination-context-copy">
            <strong>
              {room.publishedRevision
                ? `正式方案 V${room.publishedRevision}`
                : "尚未发布方案"}
            </strong>
            <span>
              {room.publishedRevision
                ? `${adopted}/${active.length} 个子任务已采用`
                : "等待共同确认"}
            </span>
          </span>
          <ChevronRight size={15} className="coordination-context-chevron" />
        </button>
        {pending && (
          <div className="coordination-pending-version">
            <span />V{room.revision} 待共同确认
          </div>
        )}
      </section>
      <section className="coordination-context-section" aria-label="交付进度">
        <div className="coordination-progress-heading">
          <h3>交付进度</h3>
          <span>
            <strong>{accepted}</strong> / {active.length}
          </span>
        </div>
        <div
          className="coordination-progress-track"
          role="progressbar"
          aria-label="子任务交付验收进度"
          aria-valuemin={0}
          aria-valuemax={100}
          aria-valuenow={progress}
          aria-valuetext={`${active.length} 个子任务中 ${accepted} 个最新交付已验收`}
        >
          <span style={{ width: `${progress}%` }} />
        </div>
        <p className="coordination-progress-caption">
          {active.length === 0
            ? "等待添加开发子任务"
            : accepted === active.length
              ? "全部交付已通过验收"
              : `还有 ${active.length - accepted} 项交付待验收`}
        </p>
        <button
          className="coordination-context-action"
          onClick={() => onNavigate("tasks")}
          aria-label="查看分工与采用状态"
        >
          <Network size={16} />
          <span>开发子任务</span>
          <span className="coordination-context-count">{active.length}</span>
          <ChevronRight size={14} />
        </button>
        <button
          className="coordination-context-action"
          onClick={() => onNavigate("deliveries")}
          aria-label="查看交付验收"
        >
          <PackageCheck size={16} />
          <span>交付验收</span>
          <ChevronRight size={14} />
        </button>
      </section>
    </aside>
  );
}
