import { useNavigate, useParams } from "react-router-dom";
import {
  useInfiniteQuery,
  useQuery,
  useQueryClient,
} from "@tanstack/react-query";
import { CheckCheck, Inbox } from "lucide-react";
import { api } from "../../shared/api";
import { Empty, ErrorNotice, Loading } from "../../shared/ui";
import { useAction } from "../../shared/useAction";
import { formatDate } from "../../shared/date";
import { AccountMenu } from "../workspaces/AccountMenu";
import { CoordinationInbox } from "../coordination/CoordinationInbox";
import { coordinationNoticesOptions } from "../coordination/queries";
import { PageLayout } from "../workspaces/PageLayout";
import { usePreparedValue } from "../../shared/usePreparedValue";
import { useInboxCount, usePendingInvitations } from "./hooks";
import { inboxCountQueryOptions, notificationQueryOptions } from "./queries";
import type { Notification } from "./queries";
const kinds: Record<string, string> = {
  ASSIGNED: "任务指派",
  MEMBER_ADDED: "加入任务",
  MENTION: "提及我的",
  REVIEW_REQUESTED: "待验收",
  REVIEW_RESULT: "验收与状态结果",
  TASK_ARCHIVED: "任务归档",
  TASK_RESTORED: "任务恢复",
};

export function InboxPage() {
  const { workspaceId } = useParams();
  const client = useQueryClient();
  const filters = usePreparedValue({ unread: false, kind: "" }, (next) =>
    client.prefetchInfiniteQuery(
      notificationQueryOptions(next.unread, next.kind),
    ),
  );
  const { unread, kind } = filters.value;
  const action = useAction();
  const navigate = useNavigate();
  const count = useInboxCount();
  const coordination = useQuery(coordinationNoticesOptions());
  const unreadCount =
    (count.data?.unread ?? 0) + (coordination.data?.length ?? 0);
  const invitations = usePendingInvitations();
  const list = useInfiniteQuery(notificationQueryOptions(unread, kind));
  const rows = list.data?.pages.flat() ?? [];
  async function refresh() {
    await Promise.all([
      client.invalidateQueries({ queryKey: ["notifications"] }),
      client.invalidateQueries({ queryKey: ["notifications-count"] }),
      client.invalidateQueries({ queryKey: ["invitations"] }),
      client.invalidateQueries({ queryKey: ["coordination-notices"] }),
    ]);
  }
  async function mark(id: number) {
    await action.run(async () => {
      await api(`/notifications/${id}/read`, "POST");
      await refresh();
    });
  }
  async function open(item: Notification) {
    await action.run(async () => {
      await api(`/notifications/${item.id}/read`, "POST");
      await refresh();
      if (!item.accessible || !item.workspaceId) return;
      const base = `/workspaces/${item.workspaceId}`;
      navigate(
        item.archived
          ? `${base}/archives/${item.issueId ? "issues" : "projects"}/${item.issueId ?? item.projectId}`
          : item.issueId
            ? `${base}/projects/${item.projectId}/issues/${item.issueId}${item.messageId ? `?message=${item.messageId}` : ""}`
            : item.projectId
              ? `${base}/projects/${item.projectId}/tasks`
              : `${base}/members`,
      );
    });
  }
  async function accept(id: string) {
    await action.run(async () => {
      const result = await api<{ workspaceId: string }>(
        `/invitations/${id}/accept`,
        "POST",
      );
      await refresh();
      await client.invalidateQueries({ queryKey: ["workspaces"] });
      navigate(`/workspaces/${result.workspaceId}/projects`);
    });
  }
  const content = (
    <PageLayout
      title="收件箱"
      badge={`${unreadCount} 未读`}
      className="inbox-page"
      filtered={filters.requested.unread || !!filters.requested.kind}
      description="跨工作空间的指派、提及与验收提醒。已读不代表已处理。"
      back={!workspaceId ? { to: "/spaces", label: "返回工作空间" } : undefined}
      controls={
        <>
          <select
            aria-label="阅读状态"
            value={filters.requested.unread ? "unread" : "all"}
            onChange={(event) =>
              void filters.select({
                ...filters.requested,
                unread: event.target.value === "unread",
              })
            }
          >
            <option value="all">全部通知</option>
            <option value="unread">未读通知</option>
          </select>
          <select
            aria-label="通知类型"
            value={filters.requested.kind}
            onChange={(event) =>
              void filters.select({
                ...filters.requested,
                kind: event.target.value,
              })
            }
          >
            <option value="">全部类型</option>
            {Object.entries(kinds).map(([value, label]) => (
              <option key={value} value={value}>
                {label}
              </option>
            ))}
          </select>
        </>
      }
      actions={
        <>
          <button
            className="header-icon-action"
            aria-label="全部标为已读"
            title="全部标为已读"
            disabled={action.pending || !unreadCount}
            onClick={() =>
              void action.run(async () => {
                const snapshot = await client.fetchQuery({
                  ...inboxCountQueryOptions(),
                  staleTime: 0,
                });
                await api("/notifications/read-all", "POST", {
                  upTo: snapshot.latestId,
                });
                await api("/coordination-notices/read-all", "POST");
                await refresh();
              })
            }
          >
            <CheckCheck size={16} />
            <span className="header-action-label">全部标为已读</span>
          </button>
          {!workspaceId && <AccountMenu compact />}
        </>
      }
    >
      <ErrorNotice
        error={list.error || count.error || invitations.error || action.error}
      />
      {filters.pending && (
        <div
          className="navigation-progress"
          role="status"
          aria-label="正在更新收件箱"
        >
          <span />
        </div>
      )}
      {!!invitations.data?.length && (
        <section className="panel inbox-invitations">
          <h2>待接受邀请</h2>
          {invitations.data.map((invite) => (
            <div className="invite-card" key={invite.id}>
              <div>
                <strong>{invite.workspaceName}</strong>
                <small>
                  邀请 {invite.email} 加入 · {formatDate(invite.expiresAt)} 到期
                </small>
              </div>
              <button
                className="primary"
                disabled={action.pending}
                onClick={() => void accept(invite.id)}
              >
                接受邀请
              </button>
            </div>
          ))}
        </section>
      )}
      <CoordinationInbox />
      {list.isPending ? (
        <Loading />
      ) : list.error ? null : rows.length ? (
        <div
          className="notification-list"
          aria-busy={filters.pending}
          inert={filters.pending}
        >
          {rows.map((item) => (
            <article
              key={item.id}
              className={`notification-item${!item.readAt ? " is-unread" : ""}`}
            >
              <button
                className="notification-content"
                onClick={() => void open(item)}
                disabled={action.pending}
              >
                <span className="notification-meta">
                  {!item.readAt && <i />}
                  {kinds[item.kind] ?? item.kind}
                  <time>{formatDate(item.createdAt)}</time>
                </span>
                <strong>{item.title}</strong>
                {item.accessible && (
                  <small>
                    {[item.workspaceName, item.projectName]
                      .filter(Boolean)
                      .join(" / ")}
                  </small>
                )}
                <span>
                  {item.accessible
                    ? `${item.actorName ?? "成员"}${item.excerpt ? ` · ${item.excerpt}` : ""}`
                    : "你已无权访问原资源。"}
                </span>
                {item.archived && item.accessible && (
                  <small>资源已归档 · 查看归档记录</small>
                )}
              </button>
              {!item.readAt && (
                <button
                  className="text-button"
                  disabled={action.pending}
                  onClick={() => void mark(item.id)}
                >
                  标为已读
                </button>
              )}
            </article>
          ))}
        </div>
      ) : (
        <Empty title={unread ? "没有未读提醒" : "暂无通知"}>
          <Inbox size={24} />
          <p className="muted">新的任务指派、提及与验收提醒会出现在这里。</p>
        </Empty>
      )}
      {list.hasNextPage && (
        <button
          disabled={list.isFetchingNextPage}
          onClick={() => void list.fetchNextPage()}
        >
          加载更早的通知
        </button>
      )}
    </PageLayout>
  );
  if (workspaceId) return content;
  return <main className="standalone-workspace-page">{content}</main>;
}
