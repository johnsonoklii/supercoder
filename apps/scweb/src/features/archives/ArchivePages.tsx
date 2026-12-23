import { useState } from "react";
import type { SubmitEvent } from "react";
import { Link, useNavigate, useParams } from "react-router-dom";
import {
  useInfiniteQuery,
  useQuery,
  useQueryClient,
} from "@tanstack/react-query";
import { ArchiveRestore } from "lucide-react";
import { api } from "../../shared/api";
import type { Member, Message } from "../../shared/types";
import { Empty, ErrorNotice, Field, Loading, Submit } from "../../shared/ui";
import { formatDate } from "../../shared/date";
import { useAction } from "../../shared/useAction";
import { ActivityFeed } from "../activity/ActivityFeed";
import { PageLayout } from "../workspaces/PageLayout";
import { archiveDetailQueryOptions, archiveListQueryOptions } from "./queries";
import type { ArchiveDetail } from "./queries";

export function ArchiveListPage({ scope }: { scope: "projects" | "issues" }) {
  const { workspaceId, projectId } = useParams();
  const query = useInfiniteQuery(
    archiveListQueryOptions(scope, workspaceId, projectId),
  );
  const items = query.data?.pages.flat() ?? [];
  return (
    <PageLayout
      title={`已归档${scope === "projects" ? "项目" : "任务"}`}
      className="archive-page"
      description="仅展示你有管理权限的资源。恢复会保留原编号、讨论和活动历史。"
      back={{
        to:
          scope === "projects"
            ? `/workspaces/${workspaceId}/projects`
            : `/workspaces/${workspaceId}/projects/${projectId}/tasks`,
        label: `返回${scope === "projects" ? "项目列表" : "任务列表"}`,
      }}
    >
      <ErrorNotice error={query.error} />
      {query.isPending ? (
        <Loading />
      ) : query.error ? null : items.length ? (
        <div className="archive-list">
          {items.map((item) => (
            <Link
              className="archive-card"
              key={item.issueId ?? item.projectId}
              to={`/workspaces/${workspaceId}/archives/${scope}/${item.issueId ?? item.projectId}`}
            >
              <ArchiveRestore size={21} />
              <div>
                <strong>{item.title}</strong>
                <small>
                  {item.archivedAt
                    ? formatDate(item.archivedAt)
                    : "历史归档时间未知"}{" "}
                  · {item.archiveReason || "未填写原因"}
                </small>
                <span>{item.projectName}</span>
              </div>
              <span>查看与恢复 →</span>
            </Link>
          ))}
        </div>
      ) : (
        <Empty title="暂无可管理的归档记录" />
      )}
      {query.hasNextPage && (
        <button
          disabled={query.isFetchingNextPage}
          onClick={() => void query.fetchNextPage()}
        >
          加载更多
        </button>
      )}
    </PageLayout>
  );
}

export function ArchiveDetailPage() {
  const { kind, id, workspaceId } = useParams();
  const valid = kind === "issues" || kind === "projects";
  const query = useQuery(archiveDetailQueryOptions(kind, id));
  if (!valid || query.isPending || query.error || !query.data)
    return (
      <PageLayout
        title="归档详情"
        back={{
          to: `/workspaces/${workspaceId}/projects`,
          label: "返回项目列表",
        }}
      >
        {!valid ? (
          <ErrorNotice error={new Error("归档类型无效")} />
        ) : query.isPending ? (
          <Loading />
        ) : (
          <ErrorNotice error={query.error} />
        )}
      </PageLayout>
    );
  return (
    <ArchiveDetailContent
      key={`${kind}-${id}`}
      kind={kind}
      id={id!}
      detail={query.data}
    />
  );
}

function ArchiveDetailContent({
  kind,
  id,
  detail,
}: {
  kind: "issues" | "projects";
  id: string;
  detail: ArchiveDetail;
}) {
  const { resource, issue } = detail;
  const action = useAction();
  const navigate = useNavigate();
  const client = useQueryClient();
  const [tab, setTab] = useState<"history" | "messages">("history");
  const members = useQuery({
    queryKey: ["members", `/projects/${resource.projectId}`],
    queryFn: ({ signal }) =>
      api<Member[]>(
        `/projects/${resource.projectId}/members`,
        "GET",
        undefined,
        signal,
      ),
    enabled: kind === "issues" && !resource.projectArchived,
  });
  const base = `/workspaces/${resource.workspaceId}`;
  async function restore(event: SubmitEvent<HTMLFormElement>) {
    event.preventDefault();
    const assigneeId = new FormData(event.currentTarget).get("assigneeId");
    await action.run(async () => {
      await api(`/archives/${kind}/${id}/restore`, "POST", {
        version: resource.version,
        assigneeId: assigneeId || undefined,
      });
      await Promise.all([
        client.invalidateQueries({ queryKey: ["personal-tasks"] }),
        client.invalidateQueries({ queryKey: ["projects"] }),
        client.invalidateQueries({ queryKey: ["project"] }),
        client.invalidateQueries({ queryKey: ["issues"] }),
        client.invalidateQueries({ queryKey: ["archives"] }),
        client.invalidateQueries({ queryKey: ["issue"] }),
        client.invalidateQueries({ queryKey: ["activities"] }),
      ]);
      navigate(
        kind === "projects"
          ? `${base}/projects/${id}/tasks`
          : `${base}/projects/${resource.projectId}/issues/${id}`,
      );
    });
  }
  return (
    <PageLayout
      title={resource.title}
      badge="已归档 · 只读"
      context={resource.projectName}
      className="archive-page"
      back={{
        to:
          kind === "projects"
            ? `${base}/archives/projects`
            : `${base}/projects/${resource.projectId}/archives`,
        label: "返回归档列表",
      }}
    >
      <section className="panel">
        <h2>归档信息</h2>
        <p>{resource.archiveReason || "历史记录未填写归档原因"}</p>
        <p className="muted">
          归档人：{resource.archivedByName ?? "历史记录未知"} · 时间：
          {resource.archivedAt
            ? formatDate(resource.archivedAt)
            : "历史记录未知"}
        </p>
        {issue && (
          <>
            <h3>任务描述</h3>
            <p className="preserve-text">{issue.description || "未填写"}</p>
            <h3>验收标准</h3>
            <p className="preserve-text">{issue.acceptance || "未填写"}</p>
          </>
        )}
        {resource.parentId && (
          <p className="muted">
            恢复前须保证父任务已恢复；若父任务已验收，未完成子任务须先重新打开父任务。
          </p>
        )}
        {resource.projectArchived && kind === "issues" ? (
          <p>
            <Link to={`${base}/archives/projects/${resource.projectId}`}>
              请先恢复所属项目 →
            </Link>
          </p>
        ) : (
          <form onSubmit={restore}>
            {issue && (
              <Field
                label="恢复后的负责人"
                hint="活跃任务必须有当前项目中的负责人；若原负责人已离开，请重新指定。"
              >
                <select
                  key={members.isSuccess ? "loaded" : "loading"}
                  name="assigneeId"
                  defaultValue={
                    members.data?.some(
                      (member) => member.id === issue.assigneeId,
                    )
                      ? issue.assigneeId!
                      : ""
                  }
                  required={issue.status !== "DONE"}
                  disabled={members.isPending || !!members.error}
                >
                  <option value="">
                    {issue.status === "DONE"
                      ? "保留历史负责人"
                      : "请选择负责人"}
                  </option>
                  {members.data?.map((member) => (
                    <option key={member.id} value={member.id}>
                      {member.displayName}
                    </option>
                  ))}
                </select>
              </Field>
            )}
            <ErrorNotice error={action.error || members.error} />
            <div className="form-actions">
              <Submit
                pending={
                  action.pending ||
                  (kind === "issues" && (members.isPending || !!members.error))
                }
              >
                恢复{kind === "issues" ? "任务" : "项目"}
              </Submit>
            </div>
          </form>
        )}
      </section>
      <nav className="inbox-filters" aria-label="归档内容">
        <button
          aria-pressed={tab === "history"}
          onClick={() => setTab("history")}
        >
          活动记录
        </button>
        {issue && (
          <button
            aria-pressed={tab === "messages"}
            onClick={() => setTab("messages")}
          >
            历史讨论
          </button>
        )}
      </nav>
      {tab === "history" ? (
        <ActivityFeed kind={kind} id={id} />
      ) : (
        <ArchivedDiscussion id={id} />
      )}
    </PageLayout>
  );
}

function ArchivedDiscussion({ id }: { id: string }) {
  const query = useInfiniteQuery({
    queryKey: ["archive-messages", id],
    initialPageParam: 0,
    queryFn: ({ pageParam, signal }) =>
      api<Message[]>(
        `/archives/issues/${id}/messages?before=${pageParam}`,
        "GET",
        undefined,
        signal,
      ),
    getNextPageParam: (page) => (page.length === 50 ? page[0]?.id : undefined),
  });
  const messages = [...(query.data?.pages.flat() ?? [])].sort(
    (left, right) => left.id - right.id,
  );
  return (
    <section className="archived-discussion">
      <ErrorNotice error={query.error} />
      {query.hasNextPage && (
        <button
          disabled={query.isFetchingNextPage}
          onClick={() => void query.fetchNextPage()}
        >
          加载更早的讨论
        </button>
      )}
      {query.isPending ? (
        <Loading />
      ) : query.error ? null : messages.length ? (
        messages.map((message) => (
          <article key={message.id}>
            <header>
              <strong>{message.authorName}</strong>
              <time>{formatDate(message.createdAt)}</time>
            </header>
            <p className="preserve-text">{message.body}</p>
          </article>
        ))
      ) : (
        <Empty title="暂无历史讨论" />
      )}
    </section>
  );
}
