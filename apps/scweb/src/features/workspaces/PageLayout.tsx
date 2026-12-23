import { useContext, useState } from "react";
import type { ReactNode } from "react";
import { Link } from "react-router-dom";
import {
  ArrowLeft,
  Info,
  PanelLeftOpen,
  SlidersHorizontal,
} from "lucide-react";
import { Modal } from "../../shared/ui";
import { WorkspaceNavigationContext } from "./navigation";
import "./page-layout.css";

export function PageLayout({
  title,
  context,
  badge,
  description,
  controls,
  filtered = false,
  actions,
  back,
  narrow = false,
  className = "",
  children,
}: {
  title: string;
  context?: string;
  badge?: ReactNode;
  description?: string;
  controls?: ReactNode;
  filtered?: boolean;
  actions?: ReactNode;
  back?: { to: string; label: string };
  narrow?: boolean;
  className?: string;
  children: ReactNode;
}) {
  const navigation = useContext(WorkspaceNavigationContext);
  const [filtersOpen, setFiltersOpen] = useState(false);
  return (
    <div className={`compact-page ${className}`}>
      <header className="compact-page-header" aria-label={`${title}工具栏`}>
        {navigation && (
          <button
            type="button"
            className="icon"
            aria-label="展开侧边导航"
            title="展开或收起侧边导航"
            onClick={navigation.toggleNavigation}
          >
            <PanelLeftOpen size={18} />
          </button>
        )}
        {back && (
          <Link
            className="compact-page-back"
            to={back.to}
            aria-label={back.label}
            title={back.label}
          >
            <ArrowLeft size={17} />
          </Link>
        )}
        <h1 title={title}>{title}</h1>
        {badge && <span className="compact-page-badge">{badge}</span>}
        {context && (
          <span className="compact-page-context" title={context}>
            {context}
          </span>
        )}
        {description && (
          <span
            className="compact-page-help"
            tabIndex={0}
            aria-label={description}
            title={description}
          >
            <Info size={15} />
          </span>
        )}
        <div className="compact-page-header-tools">
          {controls && <div className="compact-page-controls">{controls}</div>}
          {controls && (
            <button
              className={`icon compact-page-filter-toggle${filtered ? " is-filtered" : ""}`}
              aria-label="筛选"
              title="筛选"
              onClick={() => setFiltersOpen(true)}
            >
              <SlidersHorizontal size={17} />
              {filtered && <i />}
            </button>
          )}
          {actions && <div className="compact-page-actions">{actions}</div>}
        </div>
      </header>
      <div className={`compact-page-body${narrow ? " is-narrow" : ""}`}>
        {children}
      </div>
      {controls && filtersOpen && (
        <Modal title="筛选" onClose={() => setFiltersOpen(false)}>
          <div className="compact-page-filter-fields">
            {controls}
            <button className="primary" onClick={() => setFiltersOpen(false)}>
              完成
            </button>
          </div>
        </Modal>
      )}
    </div>
  );
}
