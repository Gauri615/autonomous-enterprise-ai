import type { ReactNode } from "react";
import { Link } from "react-router-dom";
import { ApiError } from "../api/client";

export function LoadingState({ label = "Loading…" }: { label?: string }) {
  return (
    <div className="state-card" role="status" aria-live="polite">
      <span className="spinner" aria-hidden="true" />
      <span>{label}</span>
    </div>
  );
}

export function EmptyState({
  title,
  children,
}: {
  title: string;
  children?: ReactNode;
}) {
  return (
    <div className="empty-state">
      <h3>{title}</h3>
      {children && <div className="muted">{children}</div>}
    </div>
  );
}

export function ErrorNotice({
  error,
  onRetry,
}: {
  error: ApiError;
  onRetry?: () => void;
}) {
  const message =
    error.status === 401
      ? "Your sign-in session has expired. Sign in again to continue."
      : error.status === 403
        ? "Your active membership is not permitted to perform this operation."
        : error.code === "ORGANIZATION_CONTEXT_REQUIRED"
          ? "Select an active organization membership before continuing."
          : error.message;

  return (
    <div className="notice notice-error" role="alert">
      <div>
        <strong>{error.status === 403 ? "Access denied" : "Request could not be completed"}</strong>
        <p>{message}</p>
        {error.correlationId && <small>Reference: {error.correlationId}</small>}
      </div>
      <div className="notice-actions">
        {error.status === 401 && <Link className="button button-secondary" to="/login">Sign in</Link>}
        {error.status === 403 && <Link className="button button-secondary" to="/organization">Review organization</Link>}
        {onRetry && <button className="button button-secondary" onClick={onRetry}>Try again</button>}
      </div>
    </div>
  );
}

export function InlineNotice({
  children,
  tone = "info",
}: {
  children: ReactNode;
  tone?: "info" | "success" | "warning";
}) {
  return <div className={`notice notice-${tone}`}>{children}</div>;
}

export function PageHeader({
  eyebrow,
  title,
  description,
  actions,
}: {
  eyebrow?: string;
  title: string;
  description?: string;
  actions?: ReactNode;
}) {
  return (
    <header className="page-header">
      <div>
        {eyebrow && <p className="eyebrow">{eyebrow}</p>}
        <h1>{title}</h1>
        {description && <p className="page-description">{description}</p>}
      </div>
      {actions && <div className="page-actions">{actions}</div>}
    </header>
  );
}

export function FieldError({ error, field }: { error: ApiError | null; field: string }) {
  const message = error?.fieldErrors.find((item) => item.field === field)?.message;
  return message ? <small className="field-error">{message}</small> : null;
}

export function formatDate(value: string | null | undefined): string {
  if (!value) return "—";
  const date = new Date(value);
  return Number.isNaN(date.getTime()) ? "—" : date.toLocaleString();
}

export function StatusBadge({ value }: { value: string }) {
  const label = value.replaceAll("_", " ");
  return <span className={`status-badge status-${value.replaceAll("_", "-")}`}>{label}</span>;
}
