import { useInfiniteQuery } from "@tanstack/react-query";
import { Clock3 } from "lucide-react";
import { Avatar, Empty, ErrorNotice, Loading } from "../../shared/ui";
import { formatDate } from "../../shared/date";
import { statuses } from "../../shared/types";
import { activityLabels, fieldLabels } from "./types";
import { activityQueryOptions } from "./queries";

function displayValue(value: string | null) {
  if (!value) return "未设置";
  return (
    statuses[value as keyof typeof statuses] ??
    (value === "ADMIN" ? "管理员" : value === "MEMBER" ? "成员" : value)
  );
}

export function ActivityFeed({
  kind,
  id,
}: {
  kind: "issues" | "projects" | "workspaces";
  id: string;
}) {
  const history = useInfiniteQuery(activityQueryOptions(kind, id));
  const records = history.data?.pages.flat() ?? [];
  return (
    <div className="activity-feed">
      <ErrorNotice error={history.error} />
      {history.isPending ? (
        <Loading />
      ) : history.error ? null : records.length ? (
        records.map((record) => (
          <article className="activity-item" key={record.id}>
            <Avatar name={record.actorName} />
            <div className="activity-content">
              <header>
                <strong>{record.actorName}</strong>
                <span>{activityLabels[record.action] ?? record.action}</span>
                <time dateTime={record.createdAt}>
                  {formatDate(record.createdAt)}
                </time>
              </header>
              {record.subjectId && (
                <small className="muted">
                  关联成员：{record.subjectName ?? record.subjectId}
                </small>
              )}
              {record.detail && <p>{record.detail}</p>}
              {!!record.changes.length && (
                <details>
                  <summary>查看 {record.changes.length} 项变更</summary>
                  {record.changes.map((change) => (
                    <div className="activity-change" key={change.field}>
                      <strong>
                        {fieldLabels[change.field] ?? change.field}
                      </strong>
                      <div>
                        <span>修改前</span>
                        <pre>{displayValue(change.before)}</pre>
                      </div>
                      <div>
                        <span>修改后</span>
                        <pre>{displayValue(change.after)}</pre>
                      </div>
                    </div>
                  ))}
                </details>
              )}
            </div>
          </article>
        ))
      ) : (
        <Empty title="暂无活动记录">
          <Clock3 size={22} />
          <p className="muted">
            后续重要操作会在这里留存。历史操作不会伪造补录。
          </p>
        </Empty>
      )}
      {history.hasNextPage && (
        <button
          onClick={() => void history.fetchNextPage()}
          disabled={history.isFetchingNextPage}
        >
          加载更早的记录
        </button>
      )}
    </div>
  );
}
