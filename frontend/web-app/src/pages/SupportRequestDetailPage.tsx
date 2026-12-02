import { useEffect, useMemo, useRef, useState } from "react";
import { Link, useParams } from "react-router-dom";
import type { FormEvent } from "react";
import { ApiError, idempotencyKeyFor } from "../api/client";
import { approvalApi, organizationApi, supportApi, toolApi } from "../api/endpoints";
import { useAuth } from "../auth/AuthProvider";
import { EmptyState, ErrorNotice, FieldError, InlineNotice, LoadingState, PageHeader, StatusBadge, formatDate } from "../components/feedback";
import type {
  AgentRunOutcome,
  Approval,
  RequestMessage,
  OrganizationMembershipDirectoryEntry,
  SupportRequestDetail,
  ToolSummary,
} from "../types";

export function SupportRequestDetailPage() {
  const { requestId = "" } = useParams();
  const { organizationContext, hasPermission } = useAuth();
  const canReadMessages = hasPermission("support-requests:messages:read");
  const canCreateMessages = hasPermission("support-requests:messages:create");
  const canAssign = hasPermission("support-requests:assign")
    && hasPermission("support-requests:read:organization");
  const canAnalyze = hasPermission("support-requests:analysis:create");
  const [request, setRequest] = useState<SupportRequestDetail | null>(null);
  const [messages, setMessages] = useState<RequestMessage[]>([]);
  const [nextMessageCursor, setNextMessageCursor] = useState<string | null>(null);
  const [analysis, setAnalysis] = useState<AgentRunOutcome | null>(null);
  const [analysisResults, setAnalysisResults] = useState<AgentRunOutcome[]>([]);
  const [nextAnalysisCursor, setNextAnalysisCursor] = useState<string | null>(null);
  const [analysisHistoryLoading, setAnalysisHistoryLoading] = useState(false);
  const [analysisHistoryError, setAnalysisHistoryError] = useState<ApiError | null>(null);
  const [memberships, setMemberships] = useState<OrganizationMembershipDirectoryEntry[]>([]);
  const [membershipCursor, setMembershipCursor] = useState<string | null>(null);
  const [membershipLoading, setMembershipLoading] = useState(false);
  const [membershipError, setMembershipError] = useState<ApiError | null>(null);
  const [tools, setTools] = useState<ToolSummary[]>([]);
  const [proposalApproval, setProposalApproval] = useState<Approval | null>(null);
  const [loading, setLoading] = useState(true);
  const [messagesLoading, setMessagesLoading] = useState(true);
  const [busyAction, setBusyAction] = useState("");
  const [error, setError] = useState<ApiError | null>(null);
  const [messageError, setMessageError] = useState<ApiError | null>(null);
  const [statusValue, setStatusValue] = useState<"in_progress" | "answered" | "escalated">("in_progress");
  const [statusReason, setStatusReason] = useState("");
  const [assigneeId, setAssigneeId] = useState("");
  const [messageBody, setMessageBody] = useState("");
  const [staffMessageKind, setStaffMessageKind] = useState<"response" | "internal_note">("response");
  const [includeTroubleshooting, setIncludeTroubleshooting] = useState(true);
  const [proposalCategory, setProposalCategory] = useState<"network" | "account" | "device" | "access">("network");
  const [proposalSymptom, setProposalSymptom] = useState("");
  const [showProposal, setShowProposal] = useState(false);
  const [proposalError, setProposalError] = useState<ApiError | null>(null);
  const idempotency = useRef<Record<string, { fingerprint: string; key: string } | null>>({});

  const isRequester = useMemo(
    () => !!request && !!organizationContext && request.requesterMembershipId === organizationContext.membershipId,
    [request, organizationContext],
  );
  const availableStatusOptions = useMemo(() => {
    if (!request) return [];
    const options: Array<"in_progress" | "answered" | "escalated"> = [];
    if (
      isRequester &&
      ["open", "in_progress", "awaiting_approval"].includes(request.status)
    ) {
      options.push("escalated");
    }
    if (
      !isRequester &&
      ["open", "awaiting_approval", "escalated", "failed"].includes(request.status)
    ) {
      options.push("in_progress");
    }
    if (
      !isRequester &&
      request.status === "in_progress" &&
      messages.some((message) => message.messageKind === "response")
    ) {
      options.push("answered");
    }
    return options;
  }, [request, isRequester, messages]);

  async function loadRequest() {
    setLoading(true);
    setError(null);
    try {
      const response = await supportApi.get(requestId);
      setRequest(response.data);
      setAssigneeId(response.data.assignedToMembershipId ?? "");
    } catch (reason) {
      setError(reason instanceof ApiError ? reason : new ApiError(0, "REQUEST_LOAD_FAILED", "The support request could not be loaded."));
    } finally {
      setLoading(false);
    }
  }

  async function loadMessages(cursor?: string, append = false) {
    if (!canReadMessages) {
      setMessages([]);
      setNextMessageCursor(null);
      setMessagesLoading(false);
      return;
    }
    setMessagesLoading(true);
    setMessageError(null);
    try {
      const response = await supportApi.listMessages(requestId, { limit: 20, cursor });
      setMessages((current) => append ? [...current, ...response.data] : response.data);
      setNextMessageCursor(response.meta.page?.nextCursor ?? null);
    } catch (reason) {
      setMessageError(reason instanceof ApiError ? reason : new ApiError(0, "MESSAGES_LOAD_FAILED", "Messages could not be loaded."));
    } finally {
      setMessagesLoading(false);
    }
  }

  async function loadAnalysisHistory(cursor?: string, append = false) {
    setAnalysisHistoryLoading(true);
    setAnalysisHistoryError(null);
    try {
      const response = await supportApi.listAnalysisResults(requestId, { limit: 20, cursor });
      setAnalysisResults((current) => append
        ? [...current, ...response.data.filter((item) => !current.some((existing) => existing.agentRunId === item.agentRunId))]
        : response.data);
      setNextAnalysisCursor(response.meta.page?.nextCursor ?? null);
      if (!append && response.data[0]) setAnalysis(response.data[0]);
    } catch (reason) {
      setAnalysisHistoryError(reason instanceof ApiError ? reason : new ApiError(0, "ANALYSIS_HISTORY_FAILED", "Previous analysis results could not be loaded."));
    } finally {
      setAnalysisHistoryLoading(false);
    }
  }

  async function loadMemberships(cursor?: string, append = false) {
    setMembershipLoading(true);
    setMembershipError(null);
    try {
      const response = await organizationApi.listMembers({ limit: 100, cursor });
      setMemberships((current) => append ? [...current, ...response.data] : response.data);
      setMembershipCursor(response.meta.page?.nextCursor ?? null);
    } catch (reason) {
      setMembershipError(reason instanceof ApiError ? reason : new ApiError(0, "MEMBERSHIP_DIRECTORY_FAILED", "The active membership directory could not be loaded."));
    } finally {
      setMembershipLoading(false);
    }
  }

  useEffect(() => {
    setAnalysis(null);
    setAnalysisResults([]);
    setProposalApproval(null);
    void loadRequest();
    void loadMessages();
    void loadAnalysisHistory();
  }, [requestId]);

  useEffect(() => {
    if (canAssign) void loadMemberships();
    else {
      setMemberships([]);
      setMembershipCursor(null);
    }
  }, [requestId, organizationContext?.membershipId, canAssign]);

  useEffect(() => {
    if (availableStatusOptions.length > 0 && !availableStatusOptions.includes(statusValue)) {
      setStatusValue(availableStatusOptions[0]);
    }
  }, [availableStatusOptions, statusValue]);

  function actionKey(action: string, payload: unknown): string {
    const next = idempotencyKeyFor(idempotency.current[action] ?? null, {
      requestId,
      payload,
    });
    idempotency.current[action] = next;
    return next.key;
  }

  async function analyze() {
    setBusyAction("analysis");
    setError(null);
    const body = { includeTroubleshooting };
    try {
      const response = await supportApi.analyze(requestId, body, actionKey("analysis", body));
      setAnalysis(response.data);
      setAnalysisResults((current) => [
        response.data,
        ...current.filter((item) => item.agentRunId !== response.data.agentRunId),
      ]);
      idempotency.current.analysis = null;
      await Promise.all([loadRequest(), loadMessages(), loadAnalysisHistory()]);
    } catch (reason) {
      setError(reason instanceof ApiError ? reason : new ApiError(0, "ANALYSIS_FAILED", "Analysis could not be completed."));
    } finally {
      setBusyAction("");
    }
  }

  async function updateStatus(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setBusyAction("status");
    setError(null);
    try {
      const response = await supportApi.updateStatus(requestId, {
        outcomeStatus: statusValue,
        ...(statusValue === "escalated" ? { reason: statusReason.trim() } : {}),
      });
      setRequest(response.data);
      setStatusReason("");
      await loadMessages();
    } catch (reason) {
      setError(reason instanceof ApiError ? reason : new ApiError(0, "STATUS_UPDATE_FAILED", "The request status could not be changed."));
    } finally {
      setBusyAction("");
    }
  }

  async function assign() {
    setBusyAction("assignment");
    setError(null);
    try {
      const response = await supportApi.assign(requestId, assigneeId.trim() || null);
      setRequest(response.data);
    } catch (reason) {
      setError(reason instanceof ApiError ? reason : new ApiError(0, "ASSIGNMENT_FAILED", "The request assignment could not be changed."));
    } finally {
      setBusyAction("");
    }
  }

  async function closeRequest() {
    setBusyAction("close");
    setError(null);
    try {
      const response = await supportApi.close(requestId);
      setRequest(response.data);
    } catch (reason) {
      setError(reason instanceof ApiError ? reason : new ApiError(0, "CLOSE_FAILED", "The request could not be closed."));
    } finally {
      setBusyAction("");
    }
  }

  async function submitMessage(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setBusyAction("message");
    setMessageError(null);
    const messageKind = isRequester ? "clarification" : staffMessageKind;
    const body = { messageKind, body: messageBody.trim() };
    try {
      await supportApi.createMessage(requestId, body, actionKey("message", body));
      idempotency.current.message = null;
      setMessageBody("");
      await loadMessages();
    } catch (reason) {
      setMessageError(reason instanceof ApiError ? reason : new ApiError(0, "MESSAGE_CREATE_FAILED", "The message could not be sent."));
    } finally {
      setBusyAction("");
    }
  }

  async function showToolProposal() {
    setShowProposal(true);
    setProposalError(null);
    if (tools.length > 0) return;
    try {
      const response = await toolApi.list();
      setTools(response.data);
    } catch (reason) {
      setProposalError(reason instanceof ApiError ? reason : new ApiError(0, "TOOLS_LOAD_FAILED", "Available simulated tools could not be loaded."));
    }
  }

  async function createApproval(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (tools.length === 0) return;
    setBusyAction("proposal");
    setProposalError(null);
    const selectedTool = tools[0];
    const body = {
      toolKey: selectedTool.toolKey,
      toolVersion: selectedTool.version,
      arguments: { category: proposalCategory, symptom: proposalSymptom.trim() },
      ...(analysis ? { agentRunId: analysis.agentRunId } : {}),
    };
    try {
      const response = await approvalApi.create(
        requestId,
        body,
        actionKey("proposal", body),
      );
      idempotency.current.proposal = null;
      setProposalApproval(response.data);
      setShowProposal(false);
      await loadRequest();
    } catch (reason) {
      setProposalError(reason instanceof ApiError ? reason : new ApiError(0, "APPROVAL_CREATE_FAILED", "The approval proposal could not be submitted."));
    } finally {
      setBusyAction("");
    }
  }

  async function loadOlderMessages() {
    if (!nextMessageCursor) return;
    await loadMessages(nextMessageCursor, true);
  }

  async function loadOlderAnalysisResults() {
    if (!nextAnalysisCursor) return;
    await loadAnalysisHistory(nextAnalysisCursor, true);
  }

  if (loading) return <LoadingState label="Loading request…" />;
  if (error && !request) return <ErrorNotice error={error} onRetry={() => void loadRequest()} />;
  if (!request) return <EmptyState title="Support request unavailable" />;

  return (
    <section>
      <PageHeader
        eyebrow="Support request"
        title={request.title}
        description={`Request ${request.requestId}`}
        actions={<StatusBadge value={request.status} />}
      />
      {error && <ErrorNotice error={error} onRetry={() => void loadRequest()} />}
      <div className="detail-grid">
        <div className="detail-main">
          <article className="panel">
            <div className="panel-heading">
              <div><h2>Request details</h2><p className="muted">Created {formatDate(request.createdAt)} · Updated {formatDate(request.updatedAt)}</p></div>
              <Link className="button button-tertiary" to="/support">Back to requests</Link>
            </div>
            <p className="body-copy">{request.description}</p>
            <dl className="inline-detail-list">
              <div><dt>Requester membership</dt><dd><code>{request.requesterMembershipId}</code></dd></div>
              <div><dt>Assigned membership</dt><dd><code>{request.assignedToMembershipId ?? "Unassigned"}</code></dd></div>
              <div><dt>Resolved</dt><dd>{formatDate(request.resolvedAt)}</dd></div>
            </dl>
          </article>

          <article className="panel">
            <div className="panel-heading">
              <div><h2>Messages</h2><p className="muted">The backend filters internal notes according to your permissions.</p></div>
            </div>
            {messageError && <ErrorNotice error={messageError} onRetry={() => void loadMessages()} />}
            {messagesLoading ? <LoadingState label="Loading messages…" /> : !canReadMessages ? (
              <InlineNotice tone="info">Message history is not available to this membership.</InlineNotice>
            ) : messages.length === 0 ? (
              <EmptyState title="No messages available">Messages may be hidden by the request’s visibility rules.</EmptyState>
            ) : (
              <div className="message-list">
                {[...messages].reverse().map((message) => (
                  <article className={`message-card${message.messageKind === "internal_note" ? " message-internal" : ""}`} key={message.messageId}>
                    <div className="message-meta">
                      <strong>{message.authorKind === "ai" ? "AI support agent" : message.authorKind === "system" ? "System" : "Organization member"}</strong>
                      <span className="message-kind">{message.messageKind.replaceAll("_", " ")}</span>
                      <time dateTime={message.createdAt}>{formatDate(message.createdAt)}</time>
                    </div>
                    <p className="body-copy pre-wrap">{message.body}</p>
                  </article>
                ))}
              </div>
            )}
            {nextMessageCursor && (
              <button className="button button-tertiary" onClick={() => void loadOlderMessages()} disabled={messagesLoading}>
                Load older messages
              </button>
            )}
            {canCreateMessages && request.status !== "closed" && (
              <form className="message-composer" onSubmit={(event) => void submitMessage(event)}>
                {!isRequester && (
                  <label className="form-field">
                    <span>Message visibility</span>
                    <select value={staffMessageKind} onChange={(event) => setStaffMessageKind(event.target.value as typeof staffMessageKind)}>
                      <option value="response">Requester-visible response</option>
                      <option value="internal_note">Internal note</option>
                    </select>
                    <small className="muted">The backend decides whether this membership can create internal notes.</small>
                  </label>
                )}
                <label className="form-field">
                  <span>{isRequester ? "Clarification" : staffMessageKind === "internal_note" ? "Internal note" : "Response"}</span>
                  <textarea value={messageBody} onChange={(event) => setMessageBody(event.target.value)} maxLength={12000} rows={4} required />
                  <small className="muted">{isRequester ? "The API accepts clarification messages from the requester." : "Message visibility is enforced by the backend."}</small>
                </label>
                {messageError && <ErrorNotice error={messageError} />}
                <button className="button button-primary" type="submit" disabled={busyAction === "message"}>
                  {busyAction === "message" ? "Sending…" : idempotency.current.message ? "Retry message" : "Send message"}
                </button>
              </form>
            )}
          </article>

          {(canAnalyze || analysisResults.length > 0 || analysisHistoryLoading || analysisHistoryError) && <article className="panel">
            <div className="panel-heading">
              <div><h2>AI support analysis</h2><p className="muted">Stored results are request-scoped and source citations are rechecked against current knowledge access.</p></div>
            </div>
            {canAnalyze && <>
              <label className="check-field">
                <input type="checkbox" checked={includeTroubleshooting} onChange={(event) => setIncludeTroubleshooting(event.target.checked)} />
                <span>Include troubleshooting suggestions</span>
              </label>
              <button
                className="button button-primary"
                onClick={() => void analyze()}
                disabled={busyAction === "analysis" || !["open", "in_progress", "failed"].includes(request.status)}
              >
                {busyAction === "analysis" ? "Analyzing…" : idempotency.current.analysis ? "Retry analysis" : "Analyze request"}
              </button>
            </>}
            {analysisHistoryError && <ErrorNotice error={analysisHistoryError} onRetry={() => void loadAnalysisHistory()} />}
            {analysisHistoryLoading && analysisResults.length === 0 ? <LoadingState label="Loading previous analyses…" /> : null}
            {analysisResults.map((result) => (
              <div className="analysis-result" key={result.agentRunId}>
                <div className="panel-heading">
                  <div><h3>Analysis outcome</h3><p className="muted">Run {result.agentRunId} · Config v{result.configVersion} · {formatDate(result.completedAt)}</p></div>
                  <StatusBadge value={result.result.recommendation} />
                </div>
                <InlineNotice tone={result.result.recommendation === "answer" ? "success" : "warning"}>
                  Decision reason: <strong>{result.result.decisionReason.replaceAll("_", " ")}</strong>
                </InlineNotice>
                <p className="body-copy pre-wrap">{result.result.answer}</p>
                {result.result.suggestions.length > 0 && (
                  <div>
                    <h4>Suggestions</h4>
                    <ul className="suggestion-list">{result.result.suggestions.map((suggestion, index) => <li key={`${index}-${suggestion}`}>{suggestion}</li>)}</ul>
                  </div>
                )}
                <div className="citation-list">
                  <h4>Evidence sources</h4>
                  {result.result.sources.length === 0 ? (
                    <p className="muted">No currently visible source citations are available.</p>
                  ) : result.result.sources.map((source) => (
                    <div className="citation-card" key={`${source.documentId}-${source.chunkId}`}>
                      <strong>{source.title}</strong>
                      <span>{source.documentKey} · revision {source.revision} · chunk {source.chunkNumber}</span>
                      {source.sourceReference && <span>Reference: {source.sourceReference}</span>}
                      <code>Document {source.documentId} · Chunk {source.chunkId}</code>
                      <Link className="text-link" to={`/knowledge?document=${source.documentId}`}>Open authorized document details</Link>
                    </div>
                  ))}
                </div>
              </div>
            ))}
            {nextAnalysisCursor && <button className="button button-tertiary" onClick={() => void loadOlderAnalysisResults()} disabled={analysisHistoryLoading}>Load older analyses</button>}
          </article>}
        </div>

        <aside className="detail-sidebar">
          <article className="panel">
            <h2>Request actions</h2>
            {hasPermission("support-requests:update") && availableStatusOptions.length > 0 ? (
              <form className="stack-form" onSubmit={(event) => void updateStatus(event)}>
                <label className="form-field">
                  <span>Available status transition</span>
                  <select value={statusValue} onChange={(event) => setStatusValue(event.target.value as typeof statusValue)}>
                    {availableStatusOptions.map((option) => (
                      <option value={option} key={option}>{option.replaceAll("_", " ")}</option>
                    ))}
                  </select>
                </label>
                {statusValue === "escalated" && (
                  <label className="form-field">
                    <span>Escalation reason</span>
                    <textarea value={statusReason} onChange={(event) => setStatusReason(event.target.value)} maxLength={1000} rows={3} required />
                    <FieldError error={error} field="reason" />
                  </label>
                )}
                <button className="button button-secondary" type="submit" disabled={busyAction === "status"}>
                  Update status
                </button>
              </form>
            ) : (
              <InlineNotice tone="info">No status transition is available for this request state in this membership view.</InlineNotice>
            )}
            {canAssign && !isRequester && (
              <>
                <hr />
                <label className="form-field">
                  <span>Assign to active membership</span>
                  <select value={assigneeId} onChange={(event) => setAssigneeId(event.target.value)}>
                    <option value="">Unassigned</option>
                    {request.assignedToMembershipId && !memberships.some((member) => member.membershipId === request.assignedToMembershipId) && (
                      <option value={request.assignedToMembershipId} disabled>Current assignment is not an active directory member</option>
                    )}
                    {memberships.map((member) => <option value={member.membershipId} key={member.membershipId}>{member.membershipId}</option>)}
                  </select>
                  <small className="muted">Only active memberships with active identities are listed.</small>
                </label>
                {membershipError && <ErrorNotice error={membershipError} onRetry={() => void loadMemberships()} />}
                {membershipLoading && <small className="muted">Loading membership directory…</small>}
                {membershipCursor && <button className="button button-tertiary" onClick={() => void loadMemberships(membershipCursor, true)} disabled={membershipLoading}>Load more members</button>}
                <button className="button button-secondary" onClick={() => void assign()} disabled={busyAction === "assignment" || request.status === "closed" || membershipLoading}>
                  {assigneeId.trim() ? "Assign request" : "Unassign request"}
                </button>
              </>
            )}
            <hr />
            {hasPermission("support-requests:close") && <button className="button button-danger" onClick={() => void closeRequest()} disabled={busyAction === "close" || request.status === "closed"}>
              {request.status === "closed" ? "Request closed" : "Close request"}
            </button>}
          </article>

          {hasPermission("approvals:create") && <article className="panel">
            <h2>Simulated diagnostic proposal</h2>
            <p className="muted">Submit an allow-listed proposal for a separate authorized reviewer. Execution remains simulation-only.</p>
            {proposalApproval && (
              <InlineNotice tone="success">
                Approval {proposalApproval.approvalId} is {proposalApproval.status}. <Link className="text-link" to={`/approvals/${proposalApproval.approvalId}`}>Open approval</Link>
              </InlineNotice>
            )}
            {!showProposal ? (
              <>
                <button
                  className="button button-secondary"
                  onClick={() => void showToolProposal()}
                  disabled={!["open", "in_progress"].includes(request.status)}
                >
                  Check available simulated tools
                </button>
                {!["open", "in_progress"].includes(request.status) && (
                  <InlineNotice tone="info">The backend accepts new proposals only while a request is open or in progress.</InlineNotice>
                )}
              </>
            ) : (
              <>
                {proposalError && <ErrorNotice error={proposalError} />}
                {tools.length === 0 && !proposalError ? (
                  <EmptyState title="No enabled simulated tools">The backend only lists tools enabled by the organization policy.</EmptyState>
                ) : tools.length > 0 && (
                  <>
                    <p className="tool-description">{tools[0].description}</p>
                    <p className="muted">{tools[0].toolKey} · version {tools[0].version}</p>
                    <p className="simulation-label">{tools[0].simulationLabel}</p>
                    <form className="stack-form" onSubmit={(event) => void createApproval(event)}>
                      <label className="form-field">
                        <span>Diagnostic category</span>
                        <select value={proposalCategory} onChange={(event) => setProposalCategory(event.target.value as typeof proposalCategory)}>
                          <option value="network">Network</option>
                          <option value="account">Account</option>
                          <option value="device">Device</option>
                          <option value="access">Access</option>
                        </select>
                      </label>
                      <label className="form-field">
                        <span>Symptom (max 240 characters)</span>
                        <textarea value={proposalSymptom} onChange={(event) => setProposalSymptom(event.target.value)} maxLength={240} rows={3} required />
                      </label>
                      <button className="button button-primary" type="submit" disabled={busyAction === "proposal"}>
                        {busyAction === "proposal" ? "Submitting…" : idempotency.current.proposal ? "Retry approval request" : "Request human approval"}
                      </button>
                    </form>
                  </>
                )}
              </>
            )}
          </article>}
        </aside>
      </div>
    </section>
  );
}
