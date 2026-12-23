import { useId } from "react";
import type { ReactNode } from "react";
import { useSearchParams } from "react-router-dom";
import { Check, CheckCircle2, Undo2 } from "lucide-react";
import { PageLayout } from "../workspaces/PageLayout";
import "./settings.css";

interface SettingsSave {
  formId: string;
  label: string;
  dirty: boolean;
  pending: boolean;
  savedMessage: string | null;
  onReset: () => void;
}

export function SettingsLayout({
  title,
  context,
  overview,
  history,
  save,
  readOnly = false,
}: {
  title: string;
  context: string;
  overview: ReactNode;
  history?: ReactNode;
  save?: SettingsSave;
  readOnly?: boolean;
}) {
  const [params, setParams] = useSearchParams();
  const historyVisible = !!history && params.get("tab") === "activity";
  const panelId = useId();

  function selectTab(tab: "general" | "activity") {
    setParams(
      (previous) => {
        const next = new URLSearchParams(previous);
        if (tab === "activity") next.set("tab", tab);
        else next.delete("tab");
        return next;
      },
      { replace: true },
    );
  }

  return (
    <PageLayout
      title={title}
      context={context}
      badge={readOnly ? "只读" : undefined}
      className="settings-page"
      actions={
        <>
          {history && (
            <nav className="settings-tabs" aria-label="设置内容">
              <button
                type="button"
                aria-pressed={!historyVisible}
                aria-controls={`${panelId}-general`}
                onClick={() => selectTab("general")}
              >
                常规
              </button>
              <button
                type="button"
                aria-pressed={historyVisible}
                aria-controls={`${panelId}-activity`}
                onClick={() => selectTab("activity")}
              >
                活动
              </button>
            </nav>
          )}
          {save && !historyVisible && (
            <div className="settings-save-actions">
              <span
                className={`settings-save-state${save.dirty ? " is-dirty" : ""}${save.savedMessage ? " is-saved" : ""}`}
                role="status"
              >
                {save.dirty ? <i /> : <CheckCircle2 size={14} />}
                <span>
                  {save.dirty
                    ? "有未保存的更改"
                    : (save.savedMessage ?? "所有更改已保存")}
                </span>
              </span>
              <button
                type="button"
                className="header-icon-action settings-reset"
                aria-label="撤销更改"
                title="撤销更改"
                disabled={!save.dirty || save.pending}
                onClick={save.onReset}
              >
                <Undo2 size={15} />
                <span className="header-action-label">撤销</span>
              </button>
              <button
                type="submit"
                className="primary header-icon-action"
                form={save.formId}
                aria-label={save.label}
                title={save.label}
                disabled={!save.dirty || save.pending}
              >
                <Check size={15} />
                <span className="header-action-label">
                  {save.pending ? "保存中…" : "保存更改"}
                </span>
              </button>
            </div>
          )}
        </>
      }
    >
      <div className="settings-content">
        <div id={`${panelId}-general`} hidden={historyVisible}>
          {overview}
        </div>
        {history && (
          <div
            id={`${panelId}-activity`}
            hidden={!historyVisible}
            className="settings-history"
          >
            {historyVisible && history}
          </div>
        )}
      </div>
    </PageLayout>
  );
}

export function SettingsSection({
  title,
  description,
  icon,
  children,
  className = "",
}: {
  title: string;
  description: string;
  icon: ReactNode;
  children: ReactNode;
  className?: string;
}) {
  const titleId = useId();
  return (
    <section
      className={`settings-section ${className}`}
      aria-labelledby={titleId}
    >
      <header className="settings-section-heading">
        <h2 id={titleId}>
          {icon}
          {title}
        </h2>
        <p>{description}</p>
      </header>
      <div className="settings-section-content">{children}</div>
    </section>
  );
}
