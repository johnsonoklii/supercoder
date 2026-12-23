import { Component, cloneElement, useEffect, useId, useRef } from "react";
import type { ErrorInfo, ReactElement, ReactNode } from "react";
import { createPortal } from "react-dom";
import { X, AlertCircle } from "lucide-react";
import { ContentSkeleton } from "./LoadingSkeleton";

export function ErrorNotice({ error }: { error: unknown }) {
  if (!error) return null;
  return (
    <div className="error" role="alert">
      <AlertCircle size={17} />
      <span>{error instanceof Error ? error.message : "操作失败，请重试"}</span>
    </div>
  );
}

export function Loading() {
  return <ContentSkeleton />;
}

export function Empty({
  title,
  children,
}: {
  title: string;
  children?: ReactNode;
}) {
  return (
    <div className="empty">
      <div className="empty-symbol">✦</div>
      <h2>{title}</h2>
      {children}
    </div>
  );
}

export function Avatar({ name }: { name: string }) {
  return (
    <span className="avatar" aria-hidden="true">
      {name.slice(0, 1).toUpperCase()}
    </span>
  );
}

export function Modal({
  title,
  onClose,
  children,
  dismissible = true,
}: {
  title: string;
  onClose: () => void;
  children: ReactNode;
  dismissible?: boolean;
}) {
  const dialog = useRef<HTMLDialogElement>(null);
  const titleId = useId();
  useEffect(() => {
    const element = dialog.current;
    element?.showModal();
    return () => element?.close();
  }, []);
  return createPortal(
    <dialog
      ref={dialog}
      onCancel={(event) => {
        event.preventDefault();
        event.stopPropagation();
        if (dismissible) onClose();
      }}
      aria-labelledby={titleId}
    >
      <header className="modal-head">
        <h2 id={titleId}>{title}</h2>
        <button
          type="button"
          className="icon"
          aria-label="关闭对话框"
          onClick={onClose}
          disabled={!dismissible}
        >
          <X size={20} />
        </button>
      </header>
      {children}
    </dialog>,
    document.body,
  );
}

export function Field({
  label,
  children,
  hint,
}: {
  label: string;
  children: ReactElement<{ id?: string }>;
  hint?: string;
}) {
  const id = useId();
  return (
    <div className="field">
      <label htmlFor={id}>{label}</label>
      {cloneElement(children, { id })}
      {hint && <small>{hint}</small>}
    </div>
  );
}

export function Submit({
  pending,
  children = "保存",
}: {
  pending: boolean;
  children?: ReactNode;
}) {
  return (
    <button className="primary" type="submit" disabled={pending}>
      {pending ? "处理中…" : children}
    </button>
  );
}

export class ErrorBoundary extends Component<
  { children: ReactNode },
  { failed: boolean }
> {
  override state = { failed: false };
  static getDerivedStateFromError() {
    return { failed: true };
  }
  override componentDidCatch(error: Error, info: ErrorInfo) {
    console.error(error, info.componentStack);
  }
  override render() {
    if (this.state.failed)
      return (
        <Empty title="页面暂时无法显示">
          <button onClick={() => window.location.reload()}>重新加载</button>
        </Empty>
      );
    return this.props.children;
  }
}
