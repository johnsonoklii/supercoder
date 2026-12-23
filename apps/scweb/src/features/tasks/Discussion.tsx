import { useEffect, useId, useLayoutEffect, useRef, useState } from "react";
import {
  useInfiniteQuery,
  useQuery,
  useQueryClient,
} from "@tanstack/react-query";
import { useSearchParams } from "react-router-dom";
import { Send, X } from "lucide-react";
import { useProfile } from "../../shared/session";
import { api } from "../../shared/api";
import type { Message, TaskMember } from "../../shared/types";
import { Avatar, Empty, ErrorNotice, Loading } from "../../shared/ui";
import { formatDate } from "../../shared/date";
import { useAction } from "../../shared/useAction";
import { discussionQueryOptions } from "./queries";
import { useTaskMembership } from "./hooks";
export function Discussion({ issueId }: { issueId: string }) {
  const profile = useProfile();
  const client = useQueryClient();
  const action = useAction();
  const [draft, setDraft] = useState("");
  const [mention, setMention] = useState<{
    start: number;
    end: number;
    query: string;
  } | null>(null);
  const [mentionIndex, setMentionIndex] = useState(0);
  const mentionListId = useId();
  const [mentioned, setMentioned] = useState<string[]>([]);
  const membership = useTaskMembership(issueId);
  const mentionCandidates = (membership.data?.members ?? []).filter(
    (member) =>
      member.id !== profile.id &&
      !mentioned.includes(member.id) &&
      member.displayName
        .toLocaleLowerCase()
        .includes(mention?.query.toLocaleLowerCase() ?? ""),
  );
  const activeMentionIndex = Math.min(
    mentionIndex,
    Math.max(0, mentionCandidates.length - 1),
  );
  const [searchParams, setSearchParams] = useSearchParams();
  const targetId = Number(searchParams.get("message"));
  const locating = Number.isSafeInteger(targetId) && targetId > 0;
  const around = useQuery({
    queryKey: ["message-location", issueId, targetId],
    queryFn: ({ signal }) =>
      api<{ target: Message; before: Message[]; after: Message[] }>(
        `/issues/${issueId}/messages/${targetId}`,
        "GET",
        undefined,
        signal,
      ),
    enabled: locating,
  });
  const viewport = useRef<HTMLDivElement>(null);
  const textarea = useRef<HTMLTextAreaElement>(null);
  const follow = useRef(true);
  const prependHeight = useRef<number | null>(null);
  const outgoing = useRef<{ signature: string; id: string } | null>(null);
  const lastRead = useRef(0);
  const history = useInfiniteQuery({
    ...discussionQueryOptions(issueId),
    enabled: !locating,
  });
  const discussionError = locating ? around.error : history.error;
  const messages = [
    ...new Map(
      (locating
        ? around.data
          ? [...around.data.before, around.data.target, ...around.data.after]
          : []
        : (history.data?.pages.flat() ?? [])
      ).map((message) => [message.id, message]),
    ).values(),
  ].sort((left, right) => left.id - right.id);
  const latestId = messages.at(-1)?.id;
  useLayoutEffect(() => {
    const element = viewport.current;
    if (!element) return;
    if (locating) {
      document
        .getElementById(`message-${targetId}`)
        ?.scrollIntoView({ block: "center" });
    } else if (prependHeight.current !== null) {
      element.scrollTop += element.scrollHeight - prependHeight.current;
      prependHeight.current = null;
    } else if (follow.current) element.scrollTop = element.scrollHeight;
  }, [latestId, messages.length, locating, targetId]);
  useEffect(() => {
    async function markRead() {
      const element = viewport.current;
      if (
        locating ||
        history.error ||
        document.visibilityState !== "visible" ||
        !latestId ||
        latestId <= lastRead.current ||
        !element ||
        element.scrollHeight - element.scrollTop - element.clientHeight > 100
      )
        return;
      try {
        await api(`/issues/${issueId}/read-position`, "POST", {
          messageId: latestId,
        });
        lastRead.current = latestId;
        void client.invalidateQueries({ queryKey: ["task-unread"] });
      } catch {
        return;
      }
    }
    void markRead();
    document.addEventListener("visibilitychange", markRead);
    const element = viewport.current;
    element?.addEventListener("scroll", markRead, { passive: true });
    return () => {
      document.removeEventListener("visibilitychange", markRead);
      element?.removeEventListener("scroll", markRead);
    };
  }, [latestId, locating, history.error, issueId, client]);
  useEffect(() => {
    if (!action.pending) textarea.current?.focus();
  }, [action.pending]);
  useEffect(() => {
    if (mention)
      document
        .getElementById(`${mentionListId}-${activeMentionIndex}`)
        ?.scrollIntoView({ block: "nearest" });
  }, [mention, mentionListId, activeMentionIndex]);
  function updateMention(element: HTMLTextAreaElement) {
    const cursor = element.selectionStart;
    const match = element.value
      .slice(0, cursor)
      .match(/(?:^|[^\w.%+@-])@([^\s@]*)$/u);
    setMention(
      match && element.selectionStart === element.selectionEnd
        ? {
            start: cursor - match[1]!.length - 1,
            end: cursor,
            query: match[1]!,
          }
        : null,
    );
    setMentionIndex(0);
  }
  function selectMention(member: TaskMember) {
    if (!mention) return;
    const replacement = `@${member.displayName} `;
    const cursor = mention.start + replacement.length;
    setDraft(
      (previous) =>
        previous.slice(0, mention.start) +
        replacement +
        previous.slice(mention.end),
    );
    setMentioned((previous) => [...previous, member.id]);
    setMention(null);
    requestAnimationFrame(() => {
      textarea.current?.focus();
      textarea.current?.setSelectionRange(cursor, cursor);
    });
  }
  async function older() {
    prependHeight.current = viewport.current?.scrollHeight ?? null;
    await history.fetchNextPage();
  }
  function showLatest() {
    follow.current = true;
    setSearchParams(
      (previous) => {
        const next = new URLSearchParams(previous);
        next.delete("message");
        return next;
      },
      { replace: true },
    );
  }
  async function latest() {
    await action.run(async () => {
      await client.fetchInfiniteQuery({
        ...discussionQueryOptions(issueId),
        staleTime: 0,
      });
      showLatest();
    });
  }
  async function send() {
    const body = draft.trim();
    if (!body || discussionError) return;
    const ids = [...mentioned].sort();
    const signature = JSON.stringify([body, ids]);
    outgoing.current =
      outgoing.current?.signature === signature
        ? outgoing.current
        : { signature, id: crypto.randomUUID() };
    const messageId = outgoing.current.id;
    await action.run(async () => {
      await api<Message>(`/issues/${issueId}/messages`, "POST", {
        body,
        clientMessageId: messageId,
        mentionedUserIds: ids,
      });
      setDraft("");
      setMentioned([]);
      setMention(null);
      outgoing.current = null;
      follow.current = true;
      if (textarea.current) textarea.current.style.height = "";
      await client.invalidateQueries({ queryKey: ["messages", issueId] });
      if (locating) {
        await history.refetch();
        showLatest();
      }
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
        {locating && (
          <div className="message-location">
            正在查看通知关联的历史消息{" "}
            <button
              className="text-button"
              disabled={action.pending}
              onClick={() => void latest()}
            >
              返回最新消息
            </button>
          </div>
        )}
        {!locating && history.hasNextPage && (
          <button
            className="older-button"
            disabled={history.isFetchingNextPage}
            onClick={older}
          >
            加载更早的消息
          </button>
        )}
        <ErrorNotice error={discussionError} />
        {discussionError ? null : (
            locating ? around.isPending : history.isPending
          ) ? (
          <Loading />
        ) : messages.length === 0 ? (
          <Empty title="在这里对齐目标，持续共享进展">
            <p className="muted">
              任务讨论会持久保存。新的协作者可以阅读历史，继续推进。
            </p>
          </Empty>
        ) : (
          messages.map((message) => (
            <article
              key={message.id}
              id={`message-${message.id}`}
              className={`message ${message.authorId === profile.id ? "own-message" : ""}${locating && message.id === targetId ? " is-target" : ""}`}
            >
              <Avatar name={message.authorName} />
              <div className="message-content">
                <header>
                  <strong>{message.authorName}</strong>
                  {message.authorId === profile.id && (
                    <span className="badge">你</span>
                  )}
                  <time dateTime={message.createdAt}>
                    {formatDate(message.createdAt)}
                  </time>
                </header>
                <p>{message.body}</p>
              </div>
            </article>
          ))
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
          rows={1}
          ref={textarea}
          aria-label="发送群聊消息"
          aria-autocomplete="list"
          aria-controls={mention ? mentionListId : undefined}
          aria-activedescendant={
            mention && mentionCandidates.length
              ? `${mentionListId}-${activeMentionIndex}`
              : undefined
          }
          placeholder="分享进展、提出问题，或补充团队需要的上下文…"
          value={draft}
          maxLength={10000}
          disabled={action.pending || !!discussionError}
          onChange={(event) => {
            setDraft(event.target.value);
            event.target.style.height = "auto";
            event.target.style.height = `${Math.min(event.target.scrollHeight, 136)}px`;
            updateMention(event.currentTarget);
          }}
          onClick={(event) => updateMention(event.currentTarget)}
          onKeyUp={(event) => {
            if (["ArrowLeft", "ArrowRight", "Home", "End"].includes(event.key))
              updateMention(event.currentTarget);
          }}
          onBlur={() => setMention(null)}
          onKeyDown={(event) => {
            if (event.nativeEvent.isComposing) return;
            if (mention) {
              if (event.key === "Escape") {
                event.preventDefault();
                setMention(null);
                return;
              }
              if (
                (event.key === "ArrowDown" || event.key === "ArrowUp") &&
                mentionCandidates.length
              ) {
                event.preventDefault();
                const direction = event.key === "ArrowDown" ? 1 : -1;
                setMentionIndex(
                  (activeMentionIndex + direction + mentionCandidates.length) %
                    mentionCandidates.length,
                );
                return;
              }
              if (event.key === "Enter" && !event.shiftKey) {
                event.preventDefault();
                const member = mentionCandidates[activeMentionIndex];
                if (member) selectMention(member);
                return;
              }
            }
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
        {!!mentioned.length && (
          <div className="mention-controls">
            {mentioned.map((id) => (
              <button
                type="button"
                className="mention-chip"
                key={id}
                disabled={action.pending}
                onClick={() =>
                  setMentioned((previous) =>
                    previous.filter((current) => current !== id),
                  )
                }
              >
                @
                {membership.data?.members.find((member) => member.id === id)
                  ?.displayName ?? "成员"}
                <X size={11} />
              </button>
            ))}
          </div>
        )}
        {mention && (
          <div className="mention-picker">
            <ErrorNotice error={membership.error} />
            <div id={mentionListId} role="listbox" aria-label="提及任务成员">
              {mentionCandidates.map((member, index) => (
                <button
                  type="button"
                  role="option"
                  aria-label={member.displayName}
                  id={`${mentionListId}-${index}`}
                  aria-selected={index === activeMentionIndex}
                  tabIndex={-1}
                  key={member.id}
                  onMouseDown={(event) => event.preventDefault()}
                  onClick={() => selectMention(member)}
                >
                  <Avatar name={member.displayName} />
                  <span>{member.displayName}</span>
                </button>
              ))}
            </div>
            {membership.isPending ? (
              <p>正在获取成员…</p>
            ) : (
              !membership.error &&
              !mentionCandidates.length && <p>没有匹配的可提及成员</p>
            )}
            <p>↑↓ 选择 · Enter 确认 · Esc 关闭</p>
          </div>
        )}
        <div className="composer-footer">
          <span>Enter 发送 · Shift + Enter 换行</span>
          <button
            className="primary"
            disabled={action.pending || !!discussionError || !draft.trim()}
            type="submit"
          >
            <Send size={16} />
            {action.pending ? "发送中…" : "发送"}
          </button>
        </div>
      </form>
    </>
  );
}
