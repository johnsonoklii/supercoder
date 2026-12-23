import { useEffect, useState } from "react";
import type { SubmitEvent } from "react";
import { useNavigate, useParams } from "react-router-dom";
import { useQuery, useQueryClient } from "@tanstack/react-query";
import { Plus, Users, Copy } from "lucide-react";
import { useProfile } from "../../shared/session";
import { api } from "../../shared/api";
import type {
  CreatedInvitation,
  Invitation,
  Member,
  Role,
} from "../../shared/types";
import {
  Avatar,
  Empty,
  ErrorNotice,
  Field,
  Loading,
  Modal,
  Submit,
} from "../../shared/ui";
import { formatDate } from "../../shared/date";
import { useAction } from "../../shared/useAction";
import { ConfirmDialog } from "../../shared/ConfirmDialog";
import { useProject, useWorkspace } from "../workspaces/hooks";
import { PageLayout } from "../workspaces/PageLayout";

type Scope = "workspace" | "project";

export function MembersPage({ scope }: { scope: Scope }) {
  const workspace = useWorkspace();
  const project = useProject();
  const { projectId } = useParams();
  const [adding, setAdding] = useState(false);
  const path =
    scope === "workspace"
      ? `/workspaces/${workspace.id}`
      : `/projects/${projectId}`;
  const members = useQuery({
    queryKey: ["members", path],
    queryFn: ({ signal }) =>
      api<Member[]>(`${path}/members`, "GET", undefined, signal),
  });
  const admin =
    scope === "workspace"
      ? workspace.role === "ADMIN"
      : project.data?.role === "ADMIN";
  const title = scope === "workspace" ? "工作空间成员" : "项目成员";
  return (
    <PageLayout
      title={title}
      context={scope === "workspace" ? workspace.name : project.data?.name}
      badge={`${members.data?.length ?? 0} 人`}
      description={
        scope === "workspace"
          ? "管理团队成员与空间权限。项目访问权由项目单独授予。"
          : "项目成员可创建任务；加入具体任务后才能查看内容和讨论。项目管理员可查看全部任务。"
      }
      actions={
        admin && (
          <button
            className="primary header-icon-action"
            aria-label={scope === "workspace" ? "邀请成员" : "添加成员"}
            title={scope === "workspace" ? "邀请成员" : "添加成员"}
            onClick={() => setAdding(true)}
          >
            <Plus size={17} />
            <span className="header-action-label">
              {scope === "workspace" ? "邀请成员" : "添加成员"}
            </span>
          </button>
        )
      }
    >
      <ErrorNotice error={members.error || project.error} />
      {members.isPending ? (
        <Loading />
      ) : (
        <section className="member-table">
          <div className="member-row table-head">
            <span>成员 · {members.data?.length ?? 0}</span>
            <span>权限</span>
            <span>操作</span>
          </div>
          {members.data?.map((member) => (
            <MemberRow
              key={member.id}
              member={member}
              path={path}
              admin={admin ?? false}
              scope={scope}
            />
          ))}
        </section>
      )}
      <p className="footnote">
        <Users size={16} />
        {scope === "workspace"
          ? "先接受空间邀请，再由项目管理员加入具体项目。"
          : "添加项目成员不会改变其工作空间角色。"}
      </p>
      {scope === "workspace" && admin && <InvitationList />}
      {adding && (
        <Modal
          title={scope === "workspace" ? "邀请成员到工作空间" : "添加项目成员"}
          onClose={() => setAdding(false)}
        >
          {scope === "workspace" ? (
            <InviteForm />
          ) : (
            <AddProjectMember
              path={path}
              existing={members.data ?? []}
              onDone={() => setAdding(false)}
            />
          )}
        </Modal>
      )}
    </PageLayout>
  );
}

function MemberRow({
  member,
  path,
  admin,
  scope,
}: {
  member: Member;
  path: string;
  admin: boolean;
  scope: Scope;
}) {
  const action = useAction();
  const [removing, setRemoving] = useState(false);
  const client = useQueryClient();
  const profile = useProfile();
  const navigate = useNavigate();
  const workspace = useWorkspace();
  async function changeRole(role: Role) {
    await action.run(async () => {
      await api(`${path}/members/${member.id}`, "PATCH", { role });
      await client.invalidateQueries();
    });
  }
  async function remove() {
    await api(`${path}/members/${member.id}`, "DELETE");
    if (profile.id === member.id)
      navigate(
        scope === "workspace"
          ? "/spaces"
          : `/workspaces/${workspace.id}/projects`,
      );
    await client.invalidateQueries();
  }
  return (
    <div className="member-row">
      <div className="person">
        <Avatar name={member.displayName} />
        <div>
          <strong>
            {member.displayName}
            {profile.id === member.id && <span className="badge">你</span>}
          </strong>
          <small>{member.email}</small>
        </div>
      </div>
      <div>
        {admin ? (
          <select
            aria-label={`${member.displayName}的角色`}
            value={member.role}
            disabled={action.pending}
            onChange={(event) => void changeRole(event.target.value as Role)}
          >
            <option value="ADMIN">管理员</option>
            <option value="MEMBER">成员</option>
          </select>
        ) : member.role === "ADMIN" ? (
          "管理员"
        ) : (
          "成员"
        )}
      </div>
      <div>
        {admin && (
          <button
            className="danger text-button"
            disabled={action.pending}
            onClick={() => setRemoving(true)}
          >
            移除
          </button>
        )}
      </div>
      <ErrorNotice error={action.error} />
      {removing && (
        <ConfirmDialog
          title="移除成员"
          confirmLabel="确认移除"
          danger
          description={`将 ${member.displayName} 移出${scope === "workspace" ? "工作空间及其中的项目" : "此项目"}？移除后会失去相关访问权；仍有未完成负责事项时须先转交。`}
          onConfirm={remove}
          onClose={() => setRemoving(false)}
        />
      )}
    </div>
  );
}

function InviteForm() {
  const workspace = useWorkspace();
  const client = useQueryClient();
  const action = useAction();
  const [created, setCreated] = useState<CreatedInvitation | null>(null);
  const [copied, setCopied] = useState(false);
  const link = created
    ? `${window.location.origin}${window.location.pathname}#/invite/${created.token}`
    : "";
  async function submit(event: SubmitEvent<HTMLFormElement>) {
    event.preventDefault();
    const email = new FormData(event.currentTarget).get("email");
    await action.run(async () => {
      const result = await api<CreatedInvitation>(
        `/workspaces/${workspace.id}/invitations`,
        "POST",
        { email },
      );
      setCreated(result);
      setCopied(false);
      await client.invalidateQueries({
        queryKey: ["workspace-invitations", workspace.id],
      });
    });
  }
  async function copy() {
    await action.run(async () => {
      await navigator.clipboard.writeText(link);
      setCopied(true);
    });
  }
  return (
    <form onSubmit={submit}>
      <p className="muted">
        邀请有效期 7
        天，仅指定邮箱对应的账号可接受。当前通过复制链接分享，不发送邮件。
      </p>
      <Field label="成员邮箱">
        <input
          name="email"
          type="email"
          maxLength={254}
          required
          placeholder="name@company.com"
        />
      </Field>
      <Submit pending={action.pending}>生成邀请链接</Submit>
      {created && (
        <div className="invite-result">
          <Field
            label="邀请链接"
            hint={`发给 ${created.email}；有效期至 ${formatDate(created.expiresAt)}`}
          >
            <input
              value={link}
              readOnly
              onFocus={(event) => event.target.select()}
            />
          </Field>
          <button type="button" disabled={action.pending} onClick={copy}>
            <Copy size={16} />
            {copied ? "已复制" : "复制链接"}
          </button>
        </div>
      )}
      <ErrorNotice error={action.error} />
    </form>
  );
}

function AddProjectMember({
  path,
  existing,
  onDone,
}: {
  path: string;
  existing: Member[];
  onDone: () => void;
}) {
  const workspace = useWorkspace();
  const action = useAction();
  const client = useQueryClient();
  const candidates = useQuery({
    staleTime: 0,
    queryKey: ["members", `/workspaces/${workspace.id}`],
    queryFn: ({ signal }) =>
      api<Member[]>(
        `/workspaces/${workspace.id}/members`,
        "GET",
        undefined,
        signal,
      ),
  });
  const available =
    candidates.data?.filter(
      (member) => !existing.some((current) => current.id === member.id),
    ) ?? [];
  async function submit(event: SubmitEvent<HTMLFormElement>) {
    event.preventDefault();
    const input = Object.fromEntries(new FormData(event.currentTarget));
    await action.run(async () => {
      await api(`${path}/members`, "POST", input);
      await client.invalidateQueries({ queryKey: ["members", path] });
      onDone();
    });
  }
  if (candidates.isPending) return <Loading />;
  return (
    <form onSubmit={submit}>
      <ErrorNotice error={candidates.error} />
      {available.length ? (
        <>
          <Field label="工作空间成员">
            <select name="userId" required>
              {available.map((member) => (
                <option key={member.id} value={member.id}>
                  {member.displayName} · {member.email}
                </option>
              ))}
            </select>
          </Field>
          <Field label="项目角色">
            <select name="role">
              <option value="MEMBER">成员</option>
              <option value="ADMIN">管理员</option>
            </select>
          </Field>
          <ErrorNotice error={action.error} />
          <Submit pending={action.pending}>添加到项目</Submit>
        </>
      ) : (
        <Empty title="没有可添加的成员">
          <p className="muted">
            请先在空间成员页面邀请新成员，并等待对方接受。
          </p>
        </Empty>
      )}
    </form>
  );
}

function InvitationList() {
  const [now, setNow] = useState(Date.now);
  useEffect(() => {
    const timer = window.setInterval(() => setNow(Date.now()), 60_000);
    return () => window.clearInterval(timer);
  }, []);
  const workspace = useWorkspace();
  const client = useQueryClient();
  const [revoking, setRevoking] = useState<Invitation | null>(null);
  const list = useQuery({
    queryKey: ["workspace-invitations", workspace.id],
    queryFn: ({ signal }) =>
      api<Invitation[]>(
        `/workspaces/${workspace.id}/invitations`,
        "GET",
        undefined,
        signal,
      ),
  });
  async function revoke(id: string) {
    await api(`/workspaces/${workspace.id}/invitations/${id}`, "DELETE");
    await client.invalidateQueries({
      queryKey: ["workspace-invitations", workspace.id],
    });
  }
  return (
    <section className="section-block">
      <h2>邀请记录</h2>
      <ErrorNotice error={list.error} />
      {revoking && (
        <ConfirmDialog
          title="撤销邀请"
          confirmLabel="确认撤销"
          danger
          description={`撤销发送给 ${revoking.email} 的邀请？撤销后，对方将无法再通过这条邀请加入工作空间。`}
          onConfirm={() => revoke(revoking.id)}
          onClose={() => setRevoking(null)}
        />
      )}
      {list.data?.map((invitation) => {
        const valid =
          !invitation.revoked &&
          !invitation.acceptedAt &&
          Date.parse(invitation.expiresAt) > now;
        return (
          <div className="invite-record" key={invitation.id}>
            <strong>{invitation.email}</strong>
            <span className="muted">
              {invitation.acceptedAt
                ? "已接受"
                : invitation.revoked
                  ? "已撤销"
                  : valid
                    ? "等待接受"
                    : "已过期"}
            </span>
            <small>{formatDate(invitation.expiresAt)} 到期</small>
            {valid && (
              <button
                className="text-button"
                onClick={() => setRevoking(invitation)}
              >
                撤销
              </button>
            )}
          </div>
        );
      })}
      {!list.isPending && !list.data?.length && (
        <p className="muted">暂无邀请记录</p>
      )}
    </section>
  );
}
