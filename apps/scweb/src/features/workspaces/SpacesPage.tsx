import { useState } from "react";
import type { SubmitEvent } from "react";
import { Link, Navigate, useNavigate, useParams } from "react-router-dom";
import { useQuery, useQueryClient } from "@tanstack/react-query";
import { Plus } from "lucide-react";
import { AccountMenu } from "./AccountMenu";
import { useProfile } from "../../shared/session";
import { api } from "../../shared/api";
import type { Invitation, Workspace } from "../../shared/types";
import {
  Empty,
  ErrorNotice,
  Field,
  Loading,
  Modal,
  Submit,
} from "../../shared/ui";
import { useAction } from "../../shared/useAction";
import { InboxLink } from "../notifications/InboxLink";
import { PageLayout } from "./PageLayout";
import { workspaceHome } from "./workspace-entry";

export function SpacesPage() {
  const profile = useProfile();
  const [create, setCreate] = useState(false);
  const spaces = useQuery({
    queryKey: ["workspaces"],
    queryFn: ({ signal }) =>
      api<Workspace[]>("/workspaces", "GET", undefined, signal),
  });
  const invitations = useQuery({
    queryKey: ["invitations"],
    queryFn: ({ signal }) =>
      api<Invitation[]>("/invitations", "GET", undefined, signal),
  });
  const destination = spaces.isSuccess
    ? workspaceHome(spaces.data, profile.id)
    : null;
  if (destination) return <Navigate to={destination} replace />;

  return (
    <main className="standalone-workspace-page">
      <PageLayout
        title="开始协作"
        context={profile.displayName}
        description="创建工作空间或接受团队邀请后，即可进入工作台。"
        actions={
          <>
            <InboxLink />
            <button
              className="primary header-icon-action"
              aria-label="创建工作空间"
              title="创建工作空间"
              onClick={() => setCreate(true)}
            >
              <Plus size={17} />
              <span className="header-action-label">创建工作空间</span>
            </button>
            <AccountMenu compact />
          </>
        }
      >
        <ErrorNotice error={spaces.error || invitations.error} />
        {spaces.isPending ? (
          <Loading />
        ) : spaces.error ? (
          <button onClick={() => void spaces.refetch()}>
            重新加载工作空间
          </button>
        ) : (
          <Empty title="创建或加入一个工作空间">
            <p className="muted">
              创建团队的协作空间，或接受下方邀请后开始工作。
            </p>
            <button className="primary" onClick={() => setCreate(true)}>
              <Plus size={17} />
              创建工作空间
            </button>
          </Empty>
        )}
        {!!invitations.data?.length && (
          <section className="pending-invites">
            <h2>待接受邀请</h2>
            {invitations.data.map((invitation) => (
              <InvitationCard key={invitation.id} invitation={invitation} />
            ))}
          </section>
        )}
        {create && <CreateWorkspace onClose={() => setCreate(false)} />}
      </PageLayout>
    </main>
  );
}

export function CreateWorkspace({ onClose }: { onClose: () => void }) {
  const navigate = useNavigate();
  const client = useQueryClient();
  const action = useAction();
  async function submit(event: SubmitEvent<HTMLFormElement>) {
    event.preventDefault();
    const name = new FormData(event.currentTarget).get("name");
    await action.run(async () => {
      const space = await api<Workspace>("/workspaces", "POST", { name });
      await client.invalidateQueries({ queryKey: ["workspaces"] });
      onClose();
      navigate(`/workspaces/${space.id}/projects`);
    });
  }
  return (
    <Modal title="创建工作空间" onClose={onClose}>
      <form onSubmit={submit}>
        <p className="muted">工作空间包含团队成员，以及多个独立授权的项目。</p>
        <Field label="工作空间名称">
          <input
            name="name"
            placeholder="例如：产品研发团队"
            maxLength={100}
            required
            autoFocus
          />
        </Field>
        <ErrorNotice error={action.error} />
        <div className="form-actions">
          <Submit pending={action.pending}>创建空间</Submit>
        </div>
      </form>
    </Modal>
  );
}

function InvitationCard({ invitation }: { invitation: Invitation }) {
  const navigate = useNavigate();
  const client = useQueryClient();
  const action = useAction();
  async function accept() {
    await action.run(async () => {
      const result = await api<{ workspaceId: string }>(
        `/invitations/${invitation.id}/accept`,
        "POST",
      );
      await Promise.all([
        client.invalidateQueries({ queryKey: ["workspaces"] }),
        client.invalidateQueries({ queryKey: ["invitations"] }),
      ]);
      navigate(`/workspaces/${result.workspaceId}/projects`);
    });
  }
  return (
    <div className="invite-card">
      <div>
        <strong>{invitation.workspaceName}</strong>
        <small>邀请 {invitation.email} 加入工作空间</small>
      </div>
      <button className="primary" disabled={action.pending} onClick={accept}>
        接受邀请
      </button>
      <ErrorNotice error={action.error} />
    </div>
  );
}

export function InvitePage() {
  const { token } = useParams();
  const preview = useQuery({
    queryKey: ["invitation-preview", token],
    queryFn: ({ signal }) =>
      api<Invitation>(
        `/invitations/preview/${token}`,
        "GET",
        undefined,
        signal,
      ),
  });
  return (
    <main className="invite-page">
      <Link to="/spaces" className="brand">
        <span className="wordmark">
          supercoder<span>.</span>
        </span>
      </Link>
      <section className="auth-card">
        <h1>加入团队工作空间</h1>
        <ErrorNotice error={preview.error} />
        {preview.isPending ? (
          <Loading />
        ) : (
          preview.data && <InvitationCard invitation={preview.data} />
        )}
        <Link to="/spaces">返回工作空间</Link>
      </section>
    </main>
  );
}
