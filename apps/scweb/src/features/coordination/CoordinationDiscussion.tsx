import { useEffect, useLayoutEffect, useRef, useState } from "react";
import { useInfiniteQuery, useQueryClient } from "@tanstack/react-query";
import { api } from "../../shared/api";
import type { Message } from "../../shared/types";
import { Avatar, Empty, ErrorNotice } from "../../shared/ui";
import { useAction } from "../../shared/useAction";
import { formatDate } from "../../shared/date";

export function CoordinationDiscussion({
  rootId,
  closed,
}: {
  rootId: string;
  closed: boolean;
}) {
  const client = useQueryClient();
  const query = useInfiniteQuery({
    queryKey: ["coordination-messages", rootId],
    initialPageParam: 0,
    queryFn: ({ pageParam, signal }) =>
      api<Message[]>(
        `/coordination/${rootId}/messages?before=${pageParam}`,
        "GET",
        undefined,
        signal,
      ),
    getNextPageParam: (page) => (page.length === 50 ? page[0]?.id : undefined),
    refetchInterval: 3000,
  });
  const [draft, setDraft] = useState("");
  const outgoing = useRef<{ body: string; id: string } | null>(null);
  const action = useAction();
  const viewport = useRef<HTMLDivElement>(null);
  const input = useRef<HTMLTextAreaElement>(null);
  const follow = useRef(true);
  const previousHeight = useRef<number | null>(null);
  const messages = [
    ...new Map(
      (query.data?.pages.flat() ?? []).map((message) => [message.id, message]),
    ).values(),
  ].sort((left, right) => left.id - right.id);
  useLayoutEffect(() => {
    const element = viewport.current;
    if (!element) return;
    if (previousHeight.current !== null) {
      element.scrollTop += element.scrollHeight - previousHeight.current;
      previousHeight.current = null;
    } else if (follow.current) element.scrollTop = element.scrollHeight;
  }, [messages.length]);
  useEffect(() => {
    if (!action.pending) input.current?.focus();
  }, [action.pending]);
  async function send() {
    const body = draft.trim();
    if (!body || closed || query.error) return;
    outgoing.current =
      outgoing.current?.body === body
        ? outgoing.current
        : { body, id: crypto.randomUUID() };
    await action.run(async () => {
      await api(`/coordination/${rootId}/messages`, "POST", {
        body,
        clientMessageId: outgoing.current!.id,
      });
      setDraft("");
      outgoing.current = null;
      follow.current = true;
      await client.invalidateQueries({
        queryKey: ["coordination-messages", rootId],
      });
    });
  }
  return (
    <>
      <div
        className="messages"
        ref={viewport}
        onScroll={() => {
          const element = viewport.current;
          if (element)
            follow.current =
              element.scrollHeight - element.scrollTop - element.clientHeight <
              100;
        }}
      >
        {query.hasNextPage && (
          <button
            className="older-button"
            disabled={query.isFetchingNextPage}
            onClick={async () => {
              previousHeight.current = viewport.current?.scrollHeight ?? null;
              await query.fetchNextPage();
            }}
          >
            加载更早的共同讨论
          </button>
        )}
        <ErrorNotice error={query.error} />
        {!query.error &&
          messages.map((message) => (
            <article className="message" key={message.id}>
              <Avatar name={message.authorName} />
              <div className="message-content">
                <header>
                  <strong>{message.authorName}</strong>
                  <time>{formatDate(message.createdAt)}</time>
                </header>
                <p>{message.body}</p>
              </div>
            </article>
          ))}
        {!query.isPending && !query.error && !messages.length && (
          <Empty title="在这里共同对齐需求与协议">
            <p>
              所有已接受协作的负责人共享本群历史；项目内部讨论仍保留在各自子任务。
            </p>
          </Empty>
        )}
      </div>
      <form
        className="composer"
        onSubmit={(event) => {
          event.preventDefault();
          void send();
        }}
      >
        <ErrorNotice error={action.error} />
        <textarea
          ref={input}
          aria-label="发送共同会话消息"
          value={draft}
          onChange={(event) => setDraft(event.target.value)}
          disabled={action.pending || closed || !!query.error}
          maxLength={10000}
          rows={2}
          placeholder={
            closed
              ? "协调任务已验收，共同会话只读"
              : "共同讨论需求、接口与交付要求…"
          }
          onKeyDown={(event) => {
            if (
              event.key === "Enter" &&
              !event.shiftKey &&
              !event.nativeEvent.isComposing
            ) {
              event.preventDefault();
              void send();
            }
          }}
        />
        <div className="composer-footer">
          <span>讨论不会自动成为已确认方案</span>
          <button
            className="primary"
            disabled={
              action.pending || closed || !!query.error || !draft.trim()
            }
          >
            发送
          </button>
        </div>
      </form>
    </>
  );
}
