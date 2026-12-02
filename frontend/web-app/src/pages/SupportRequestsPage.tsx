import { useEffect, useRef, useState } from "react";
import { Link, useNavigate } from "react-router-dom";
import type { FormEvent } from "react";
import { ApiError, idempotencyKeyFor } from "../api/client";
import { supportApi } from "../api/endpoints";
import { useAuth } from "../auth/AuthProvider";
import { EmptyState, ErrorNotice, FieldError, LoadingState, PageHeader, StatusBadge, formatDate } from "../components/feedback";
import type { SupportRequestStatus, SupportRequestSummary } from "../types";

const requestStatuses: SupportRequestStatus[] = [
  "open",
  "in_progress",
  "answered",
  "escalated",
  "awaiting_approval",
  "rejected",
  "failed",
  "closed",
];

export function SupportRequestsPage() {
  const navigate = useNavigate();
  const { hasPermission } = useAuth();
  const canRead = hasPermission("support-requests:read:own")
    || hasPermission("support-requests:read:organization");
  const canCreate = hasPermission("support-requests:create");
  const [requests, setRequests] = useState<SupportRequestSummary[]>([]);
  const [statusFilter, setStatusFilter] = useState<SupportRequestStatus | "">("");
  const [cursorStack, setCursorStack] = useState<Array<string | undefined>>([undefined]);
  const [nextCursor, setNextCursor] = useState<string | null>(null);
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState<ApiError | null>(null);
  const [title, setTitle] = useState("");
  const [description, setDescription] = useState("");
  const idempotency = useRef<{ fingerprint: string; key: string } | null>(null);

  const cursor = cursorStack[cursorStack.length - 1];

  async function loadRequests() {
    setLoading(true);
    setError(null);
    try {
      const page = await supportApi.list({ limit: 20, cursor, status: statusFilter });
      setRequests(page.data);
      setNextCursor(page.meta.page?.nextCursor ?? null);
    } catch (reason) {
      setError(reason instanceof ApiError ? reason : new ApiError(0, "REQUEST_LOAD_FAILED", "Support requests could not be loaded."));
    } finally {
      setLoading(false);
    }
  }

  useEffect(() => {
    if (canRead) void loadRequests();
    else setLoading(false);
  }, [cursor, statusFilter, canRead]);

  async function createRequest(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const body = { title: title.trim(), description: description.trim() };
    const key = idempotencyKeyFor(idempotency.current, body);
    idempotency.current = key;
    setSaving(true);
    setError(null);
    try {
      const response = await supportApi.create(body, key.key);
      idempotency.current = null;
      navigate(`/support/${response.data.requestId}`);
    } catch (reason) {
      setError(reason instanceof ApiError ? reason : new ApiError(0, "REQUEST_CREATE_FAILED", "The support request could not be created."));
    } finally {
      setSaving(false);
    }
  }

  function changeFilter(value: SupportRequestStatus | "") {
    setStatusFilter(value);
    setCursorStack([undefined]);
  }

  return (
    <section>
      <PageHeader
        eyebrow="Employee support"
        title="Support requests"
        description="Review requests in the scope granted to your active organization membership."
      />
      {error && <ErrorNotice error={error} onRetry={() => void loadRequests()} />}
      <div className="support-layout">
        {canRead && <div className="panel request-list-panel">
          <div className="panel-heading">
            <div>
              <h2>Requests</h2>
              <p className="muted">Filters and pagination match the support API.</p>
            </div>
            <label className="compact-field">
              <span>Status</span>
              <select value={statusFilter} onChange={(event) => changeFilter(event.target.value as SupportRequestStatus | "")}>
                <option value="">All statuses</option>
                {requestStatuses.map((status) => <option value={status} key={status}>{status.replaceAll("_", " ")}</option>)}
              </select>
            </label>
          </div>
          {loading ? <LoadingState label="Loading support requests…" /> : requests.length === 0 ? (
            <EmptyState title="No requests found">Try another supported status filter, or create a request.</EmptyState>
          ) : (
            <div className="request-table">
              {requests.map((request) => (
                <Link className="request-row" to={`/support/${request.requestId}`} key={request.requestId}>
                  <span className="request-row-main">
                    <strong>{request.title}</strong>
                    <small>Updated {formatDate(request.updatedAt)}</small>
                  </span>
                  <StatusBadge value={request.status} />
                </Link>
              ))}
            </div>
          )}
          <div className="pagination-row">
            <button
              className="button button-tertiary"
              onClick={() => setCursorStack((current) => current.length > 1 ? current.slice(0, -1) : current)}
              disabled={loading || cursorStack.length <= 1}
            >
              Previous
            </button>
            <span className="muted">Page {cursorStack.length}</span>
            <button
              className="button button-tertiary"
              onClick={() => nextCursor && setCursorStack((current) => [...current, nextCursor])}
              disabled={loading || !nextCursor}
            >
              Next
            </button>
          </div>
        </div>}

        {canCreate && <form className="panel create-request-panel" onSubmit={(event) => void createRequest(event)}>
          <h2>Create a support request</h2>
          <p className="muted">The API accepts a title and description. Requester identity and organization are server-resolved.</p>
          <label className="form-field">
            <span>Title</span>
            <input value={title} onChange={(event) => setTitle(event.target.value)} maxLength={255} required />
            <FieldError error={error} field="title" />
          </label>
          <label className="form-field">
            <span>Description</span>
            <textarea value={description} onChange={(event) => setDescription(event.target.value)} maxLength={12000} rows={6} required />
            <FieldError error={error} field="description" />
          </label>
          <button className="button button-primary" type="submit" disabled={saving}>
            {saving ? "Creating…" : idempotency.current ? "Retry request" : "Create request"}
          </button>
        </form>}
      </div>
    </section>
  );
}
