import { useProfile } from "../../shared/session";
import { api, resetCsrf } from "../../shared/api";
import { useAction } from "../../shared/useAction";
import { Avatar, ErrorNotice, Modal } from "../../shared/ui";
import { useState } from "react";

export function AccountMenu({ compact = false }: { compact?: boolean }) {
  const profile = useProfile();
  const action = useAction();
  const [open, setOpen] = useState(false);

  async function logout() {
    await action.run(async () => {
      await api("/auth/logout", "POST");
      resetCsrf();
      window.dispatchEvent(new Event("session-expired"));
    });
  }

  const account = (
    <div className="account">
      <Avatar name={profile.displayName} />
      <div>
        <strong>{profile.displayName}</strong>
        <small>{profile.email}</small>
      </div>
      <button onClick={logout} disabled={action.pending}>
        退出登录
      </button>
      <ErrorNotice error={action.error} />
    </div>
  );
  if (!compact) return account;
  return (
    <>
      <button
        className="workbench-account-trigger"
        aria-label="账号菜单"
        title={profile.displayName}
        onClick={() => setOpen(true)}
      >
        <Avatar name={profile.displayName} />
      </button>
      {open && (
        <Modal title="账号" onClose={() => setOpen(false)}>
          <div className="workbench-account-dialog">{account}</div>
        </Modal>
      )}
    </>
  );
}
