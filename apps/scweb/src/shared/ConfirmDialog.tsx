import { useState } from "react";
import type { SubmitEvent } from "react";
import { ErrorNotice, Field, Modal } from "./ui";
import { useAction } from "./useAction";

export function ConfirmDialog({
  title,
  description,
  confirmLabel = "确认",
  danger = false,
  reason,
  onConfirm,
  onClose,
}: {
  title: string;
  description: string;
  confirmLabel?: string;
  danger?: boolean;
  reason?: { required: boolean; hint?: string; label?: string };
  onConfirm: (reason: string) => Promise<void>;
  onClose: () => void;
}) {
  const action = useAction();
  const [explanation, setExplanation] = useState("");
  async function submit(event: SubmitEvent<HTMLFormElement>) {
    event.preventDefault();
    event.stopPropagation();
    const success = await action.run(() => onConfirm(explanation.trim()));
    if (success) onClose();
  }
  return (
    <Modal title={title} onClose={onClose} dismissible={!action.pending}>
      <form className="confirmation-form" onSubmit={submit}>
        <p className="confirmation-description">{description}</p>
        {reason && (
          <Field
            label={
              reason.label ??
              (reason.required ? "归档原因" : "归档原因（选填）")
            }
            hint={reason.hint}
          >
            <textarea
              rows={3}
              maxLength={2000}
              required={reason.required}
              value={explanation}
              disabled={action.pending}
              onChange={(event) => setExplanation(event.target.value)}
              placeholder={
                reason.label
                  ? `填写${reason.label}，方便团队后续查阅`
                  : "说明这次归档的原因，方便团队后续查阅"
              }
            />
          </Field>
        )}
        <ErrorNotice error={action.error} />
        <div className="form-actions confirmation-actions">
          <button
            type="button"
            autoFocus={!reason}
            onClick={onClose}
            disabled={action.pending}
          >
            取消
          </button>
          <button
            type="submit"
            className={danger ? "danger" : "primary"}
            disabled={
              action.pending || (reason?.required && !explanation.trim())
            }
          >
            {action.pending ? "处理中…" : confirmLabel}
          </button>
        </div>
      </form>
    </Modal>
  );
}
