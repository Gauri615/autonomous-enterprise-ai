import { useEffect, useState } from "react";
import { Link } from "react-router-dom";
import { ApiError } from "../api/client";
import { supportApi } from "../api/endpoints";
import { useAuth } from "../auth/AuthProvider";
import { EmptyState, ErrorNotice, LoadingState, PageHeader, StatusBadge, formatDate } from "../components/feedback";
import type { SupportRequestSummary } from "../types";

export function DashboardPage() {
  const { organizationContext } = useAuth();
  const [requests, setRequests] = useState<SupportRequestSummary[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<ApiError | null>(null);

  async function loadRecent() {
    setLoading(true);
    setError(null);
    try {
      const page = await supportApi.list({ limit: 5 });
      setRequests(page.data);
    } catch (reason) {
      setError(reason instanceof ApiError ? reason : new ApiError(0, "REQUEST_LOAD_FAILED", "Recent requests could not be loaded."));
    } finally {
      setLoading(false);
    }
  }

  useEffect(() => {
    void loadRecent();
  }, []);

  return (
    <section>
      <PageHeader
        eyebrow="Workspace overview"
        title={`Welcome${organizationContext ? ` to ${organizationContext.organizationName}` : ""}`}
        description="Work with support requests, permission-filtered knowledge, approvals, and simulated actions."
        actions={<Link className="button button-primary" to="/support">Open support requests</Link>}
      />
      <div className="dashboard-grid">
        <article className="panel feature-card">
          <span className="feature-mark">01</span>
          <h2>Support workspace</h2>
          <p>Review requests, exchange messages, and request a bounded AI analysis.</p>
          <Link className="text-link" to="/support">Browse support requests →</Link>
        </article>
        <article className="panel feature-card">
          <span className="feature-mark">02</span>
          <h2>Knowledge base</h2>
          <p>Search and manage knowledge through the backend’s document-level permissions.</p>
          <Link className="text-link" to="/knowledge">Open knowledge base →</Link>
        </article>
        <article className="panel feature-card">
          <span className="feature-mark">03</span>
          <h2>Human review</h2>
          <p>Review pending proposals. Approved tools remain simulation-only.</p>
          <Link className="text-link" to="/approvals">Review approvals →</Link>
        </article>
      </div>
      <div className="panel section-panel">
        <div className="panel-heading">
          <div>
            <h2>Recent support requests</h2>
            <p className="muted">Showing the latest items returned by your authorized request scope.</p>
          </div>
          <button className="button button-tertiary" onClick={() => void loadRecent()} disabled={loading}>Refresh</button>
        </div>
        {error && <ErrorNotice error={error} onRetry={() => void loadRecent()} />}
        {loading ? <LoadingState label="Loading recent requests…" /> : requests.length === 0 ? (
          <EmptyState title="No support requests returned">
            Create a request to begin, or check that your membership has request-read access.
          </EmptyState>
        ) : (
          <div className="table-wrap">
            <table>
              <thead><tr><th>Request</th><th>Status</th><th>Updated</th><th><span className="sr-only">Open</span></th></tr></thead>
              <tbody>
                {requests.map((request) => (
                  <tr key={request.requestId}>
                    <td><Link className="text-link" to={`/support/${request.requestId}`}>{request.title}</Link></td>
                    <td><StatusBadge value={request.status} /></td>
                    <td>{formatDate(request.updatedAt)}</td>
                    <td><Link className="button button-small button-tertiary" to={`/support/${request.requestId}`}>View</Link></td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>
    </section>
  );
}
