import { useEffect, useRef, useState } from "react";
import { Link, useNavigate, useParams } from "react-router-dom";
import { ApiError, idempotencyKeyFor } from "../api/client";
import { approvalApi, toolApi } from "../api/endpoints";
import { useAuth } from "../auth/AuthProvider";
import { useToolExecutionHistory } from "../components/ToolExecutionHistory";
import { EmptyState, ErrorNotice, InlineNotice, LoadingState, PageHeader, StatusBadge, formatDate } from "../components/feedback";
import type { Approval } from "../types";

type ApprovalFilter = "PENDING" | "APPROVED" | "REJECTED" | "EXPIRED";

export function ApprovalsPage() {
  const { approvalId } = useParams();
  const navigate = useNavigate();
  const { organizationContext, hasPermission } = useAuth();
  const { remember } = useToolExecutionHistory();
  const [approvals, setApprovals] = useState<Approval[]>([]);
  const [approval, setApproval] = useState<Approval | null>(null);
  const [filter, setFilter] = useState<ApprovalFilter>("PENDING");
  const [loadingList, setLoadingList] = useState(true);
  const [loadingDetail, setLoadingDetail] = useState(false);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<ApiError | null>(null);
  const [notice, setNotice] = useState("");
  const [, setExpiryRevision] = useState(0);
  const executeKey = useRef<{ fingerprint: string; key: string } | null>(null);

  async function loadApprovals() {
    setLoadingList(true);
    setError(null);
    try {
      const response = await approvalApi.list(filter, 50);
      setApprovals(response.data);
    } catch (reason) {
      setError(reason instanceof ApiError ? reason : new ApiError(0, "APPROVALS_LOAD_FAILED", "Approvals could not be loaded."));
    } finally {
      setLoadingList(false);
    }
  }

  async function loadApproval(id: string) {
    setLoadingDetail(true);
    setError(null);
    try {
      const response = await approvalApi.get(id);
      setApproval(response.data);
    } catch (reason) {
      setApproval(null);
      setError(reason instanceof ApiError ? reason : new ApiError(0, "APPROVAL_LOAD_FAILED", "Approval details could not be loaded."));
    } finally {
      setLoadingDetail(false);
    }
  }

  useEffect(() => {
    void loadApprovals();
  }, [filter]);

  useEffect(() => {
    setApproval(null);
    setNotice("");
    if (approvalId) void loadApproval(approvalId);
  }, [approvalId]);

  useEffect(() => {
    if (!approval) return;
    const expiresAt = new Date(approval.expiresAt).getTime();
    const delay = expiresAt - Date.now();
    if (!Number.isFinite(expiresAt) || delay <= 0) return;
    const timer = window.setTimeout(() => setExpiryRevision(Date.now()), delay);
    return () => window.clearTimeout(timer);
  }, [approval]);

  async function decide(decision: "approve" | "reject") {
    if (!approval) return;
    setBusy(true);
    setError(null);
    setNotice("");
    try {
      const response = decision === "approve"
        ? await approvalApi.approve(approval.approvalId)
        : await approvalApi.reject(approval.approvalId);
      setApproval(response.data);
      await loadApprovals();
    } catch (reason) {
      const apiError = reason instanceof ApiError ? reason : new ApiError(0, "APPROVAL_DECISION_FAILED", "The approval decision could not be recorded.");
      setError(apiError);
      if (apiError.status === 409) {
        setNotice("The approval may have expired or already been decided. Its current server state is being reloaded.");
        await loadApproval(approval.approvalId);
        await loadApprovals();
      }
    } finally {
      setBusy(false);
    }
  }

  async function executeSimulation() {
    if (!approval) return;
    setBusy(true);
    setError(null);
    setNotice("");
    const body = { approvalId: approval.approvalId };
    const keyed = idempotencyKeyFor(executeKey.current, body);
    executeKey.current = keyed;
    try {
      const response = await toolApi.execute(approval.approvalId, keyed.key);
      remember(response.data);
      executeKey.current = null;
      navigate("/tool-executions");
    } catch (reason) {
      const apiError = reason instanceof ApiError ? reason : new ApiError(0, "SIMULATION_FAILED", "The simulated execution could not be completed.");
      setError(apiError);
      if (apiError.status === 409) {
        setNotice("Execution was not authorized or the approval is no longer eligible. The backend remains authoritative.");
      }
    } finally {
      setBusy(false);
    }
  }

  const isRequester = !!approval && approval.requestedByMembershipId === organizationContext?.membershipId;
  const isUnexpired = !!approval && Date.now() < new Date(approval.expiresAt).getTime();
  const decisionAllowed = approval?.status === "pending"
    && isUnexpired
    && !isRequester
    && hasPermission("approvals:review");

  return (
    <section>
      <PageHeader
        eyebrow="Human control"
        title={approvalId ? "Approval details" : "Approvals"}
        description="Review the exact proposal, provenance, expiry, and server-enforced decision state."
        actions={approvalId ? <Link className="button button-tertiary" to="/approvals">All approvals</Link> : undefined}
      />
      {error && <ErrorNotice error={error} onRetry={() => approvalId ? void loadApproval(approvalId) : void loadApprovals()} />}
      {notice && <InlineNotice tone="warning">{notice}</InlineNotice>}

      <div className="approval-layout">
        <div className="panel approval-list-panel">
          <div className="panel-heading">
            <div><h2>Approval queue</h2><p className="muted">The API defaults to pending items and caps this list at 100.</p></div>
            <label className="compact-field">
              <span>Status</span>
              <select value={filter} onChange={(event) => setFilter(event.target.value as ApprovalFilter)}>
                <option value="PENDING">Pending</option>
                <option value="APPROVED">Approved</option>
                <option value="REJECTED">Rejected</option>
                <option value="EXPIRED">Expired</option>
              </select>
            </label>
          </div>
          {loadingList ? <LoadingState label="Loading approvals…" /> : approvals.length === 0 ? (
            <EmptyState title="No approvals in this state">Only records returned by your authorized organization-scoped API are shown.</EmptyState>
          ) : (
            <div className="request-table">
              {approvals.map((item) => (
                <Link
                  className={`request-row${item.approvalId === approvalId ? " request-row-active" : ""}`}
                  to={`/approvals/${item.approvalId}`}
                  key={item.approvalId}
                >
                  <span className="request-row-main">
                    <strong>{item.toolKey}</strong>
                    <small>Request {item.requestId} · Expires {formatDate(item.expiresAt)}</small>
                  </span>
                  <StatusBadge value={item.status} />
                </Link>
              ))}
            </div>
          )}
        </div>

        <div className="panel approval-detail-panel">
          {!approvalId ? (
            <EmptyState title="Select an approval">Open an item to inspect its proposal and provenance.</EmptyState>
          ) : loadingDetail ? (
            <LoadingState label="Loading approval details…" />
          ) : !approval ? (
            <EmptyState title="Approval unavailable">The record may not exist or may not be visible to this membership.</EmptyState>
          ) : (
            <>
              <div className="panel-heading">
                <div><h2>Review proposal</h2><p className="muted">{approval.approvalId}</p></div>
                <StatusBadge value={approval.status} />
              </div>
              {isRequester && approval.status === "pending" && (
                <InlineNotice tone="warning">You requested this approval. Self-review is blocked by the backend.</InlineNotice>
              )}
              {approval.status === "expired" && <InlineNotice tone="warning">This approval has expired and cannot authorize execution.</InlineNotice>}
              <dl className="detail-list">
                <div><dt>Support request</dt><dd><Link className="text-link" to={`/support/${approval.requestId}`}>{approval.requestId}</Link></dd></div>
                <div><dt>Tool</dt><dd>{approval.toolKey} · version {approval.toolVersion}</dd></div>
                <div><dt>Policy version</dt><dd>{approval.policyVersion}</dd></div>
                <div><dt>Requested by membership</dt><dd><code>{approval.requestedByMembershipId}</code></dd></div>
                <div><dt>Decided by membership</dt><dd><code>{approval.decidedByMembershipId ?? "—"}</code></dd></div>
                <div><dt>Requested</dt><dd>{formatDate(approval.requestedAt)}</dd></div>
                <div><dt>Expires</dt><dd>{formatDate(approval.expiresAt)}</dd></div>
                <div><dt>Agent run</dt><dd><code>{approval.agentRunId ?? "Not linked"}</code></dd></div>
                <div><dt>Agent definition</dt><dd><code>{approval.agentDefinitionId ?? "Not linked"}</code></dd></div>
                <div><dt>Configuration version</dt><dd>{approval.configVersion ?? "Not linked"}</dd></div>
              </dl>
              <div className="proposal-box">
                <h3>Proposed action (read-only)</h3>
                <dl className="detail-list">
                  <div><dt>Category</dt><dd>{approval.proposedAction.category}</dd></div>
                  <div><dt>Symptom</dt><dd>{approval.proposedAction.symptom}</dd></div>
                </dl>
                <p className="simulation-label">Approval applies only to this proposal and its recorded policy/configuration provenance.</p>
              </div>
              {approval.status === "pending" && !isUnexpired && (
                <InlineNotice tone="warning">The displayed expiry has passed. The backend will persist and enforce expiry on access or decision.</InlineNotice>
              )}
              {approval.status === "approved" && !isUnexpired && (
                <InlineNotice tone="warning">This approval has expired and can no longer authorize tool execution.</InlineNotice>
              )}
              {decisionAllowed ? (
                <div className="button-row">
                  <button className="button button-primary" onClick={() => void decide("approve")} disabled={busy}>
                    {busy ? "Recording…" : "Approve proposal"}
                  </button>
                  <button className="button button-danger" onClick={() => void decide("reject")} disabled={busy}>
                    Reject proposal
                  </button>
                </div>
              ) : approval.status === "pending" && !isRequester && (
                <InlineNotice tone="info">This decision is not available in the current state. Refresh the record or verify reviewer permissions.</InlineNotice>
              )}
              {approval.status === "approved" && hasPermission("tools:execute") && (
                <div className="execution-callout">
                  <h3>Execute simulated tool</h3>
                  <p className="muted">The backend rechecks membership, permission, expiry, request state, tool definition, policy version, and proposal integrity.</p>
                  <button className="button button-primary" onClick={() => void executeSimulation()} disabled={busy || !isUnexpired}>
                    {busy ? "Running simulation…" : executeKey.current ? "Retry simulation" : "Run approved simulation"}
                  </button>
                </div>
              )}
              {approval.status === "approved" && !hasPermission("tools:execute") && (
                <InlineNotice tone="info">This membership can inspect the approval but is not permitted to execute simulated tools.</InlineNotice>
              )}
            </>
          )}
        </div>
      </div>
    </section>
  );
}
