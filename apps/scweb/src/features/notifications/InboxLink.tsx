import { NavLink } from "react-router-dom";
import { Inbox } from "lucide-react";
import { useInboxCount, usePendingInvitations } from "./hooks";
import { useQuery } from "@tanstack/react-query";
import { coordinationNoticesOptions } from "../coordination/queries";

export function InboxLink({
  to = "/inbox",
  onNavigate,
}: {
  to?: string;
  onNavigate?: () => void;
}) {
  const notifications = useInboxCount();
  const invitations = usePendingInvitations();
  const coordination = useQuery(coordinationNoticesOptions());
  const count =
    (notifications.data?.unread ?? 0) +
    (invitations.data?.length ?? 0) +
    (coordination.data?.length ?? 0);
  return (
    <NavLink to={to} onClick={onNavigate}>
      <Inbox size={20} />
      <span>收件箱</span>
      {count > 0 && (
        <span
          className="notification-count"
          aria-label={`${count} 条未读或待处理`}
        >
          {count > 99 ? "99+" : count}
        </span>
      )}
    </NavLink>
  );
}
