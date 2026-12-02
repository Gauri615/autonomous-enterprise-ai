import { useEffect, useState } from "react";
import type { FormEvent } from "react";
import { ApiError } from "../api/client";
import { toolApi } from "../api/endpoints";
import { useToolExecutionHistory } from "../components/ToolExecutionHistory";
import { EmptyState, ErrorNotice, InlineNotice, PageHeader, StatusBadge, formatDate } from "../components/feedback";
import type { ToolExecution, ToolExecutionHistoryItem } from "../types";

export function ToolExecutionsPage() {
  const { records, remember } = useToolExecutionHistory();
  const [executionId, setExecutionId] = useState("");
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<ApiError | null>(null);
  const [loaded, setLoaded] = useState<ToolExecution | null>(null);
  const [history, setHistory] = useState<ToolExecutionHistoryItem[]>([]);
  const [historyError, setHistoryError] = useState<ApiError | null>(null);
  const [historyLoading, setHistoryLoading] = useState(true);
  const [cursorStack, setCursorStack] = useState<Array<string | undefined>>([undefined]);
  const [nextCursor, setNextCursor] = useState<string | null>(null);
  const cursor = cursorStack[cursorStack.length - 1];

  async function loadHistory() {
    setHistoryLoading(true);
    setHistoryError(null);
    try {
      const response = await toolApi.listExecutions({ limit: 20, cursor });
      setHistory(response.data);
      setNextCursor(response.meta.page?.nextCursor ?? null);
    } catch (reason) {
      setHistoryError(reason instanceof ApiError ? reason : new ApiError(0, "EXECUTION_HISTORY_FAILED", "Execution history could not be loaded."));
    } finally {
      setHistoryLoading(false);
    }
  }

  useEffect(() => {
    void loadHistory();
  }, [cursor]);

  async function findExecution(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setLoading(true);
    setError(null);
    setLoaded(null);
    try {
      const response = await toolApi.getExecution(executionId.trim());
      setLoaded(response.data);
      remember(response.data);
    } catch (reason) {
      setError(reason instanceof ApiError ? reason : new ApiError(0, "EXECUTION_LOAD_FAILED", "The execution could not be loaded."));
    } finally {
      setLoading(false);
    }
  }

  return (
    <section>
      <PageHeader
        eyebrow="Simulation history"
        title="Tool executions"
        description="Inspect only executions returned by the simulated-tool API."
      />
      <InlineNotice tone="info">
        History includes safe result summaries and approval, tool, policy, run, and configuration provenance. The backend remains authoritative for access.
      </InlineNotice>
      <form className="panel lookup-form" onSubmit={(event) => void findExecution(event)}>
        <label className="form-field">
          <span>Execution ID</span>
          <input value={executionId} onChange={(event) => setExecutionId(event.target.value)} required />
        </label>
        <button className="button button-primary" type="submit" disabled={loading}>
          {loading ? "Looking up…" : "Load execution"}
        </button>
      </form>
      {error && <ErrorNotice error={error} />}
      {loaded && <ExecutionCard execution={loaded} />}
      <div className="panel section-panel">
        <div className="panel-heading">
          <div><h2>Stored execution history</h2><p className="muted">Organization-wide records visible to your active membership.</p></div>
          <button className="button button-tertiary" onClick={() => void loadHistory()} disabled={historyLoading}>Refresh</button>
        </div>
        {historyError && <ErrorNotice error={historyError} onRetry={() => void loadHistory()} />}
        {historyLoading ? <p className="muted">Loading execution history…</p> : history.length === 0 ? (
          <EmptyState title="No executions found">There are no stored simulated executions in this authorized view.</EmptyState>
        ) : (
          <div className="execution-list">
            {history.map((item) => <ExecutionHistoryCard item={item} key={item.execution.executionId} />)}
          </div>
        )}
        <div className="pagination-row">
          <button className="button button-tertiary" onClick={() => setCursorStack((current) => current.length > 1 ? current.slice(0, -1) : current)} disabled={historyLoading || cursorStack.length <= 1}>Previous</button>
          <span className="muted">Page {cursorStack.length}</span>
          <button className="button button-tertiary" onClick={() => nextCursor && setCursorStack((current) => [...current, nextCursor])} disabled={historyLoading || !nextCursor}>Next</button>
        </div>
      </div>
      <div className="panel section-panel">
        <div className="panel-heading"><div><h2>Executions from this tab</h2><p className="muted">Convenient local references are cleared when this tab is refreshed.</p></div></div>
        {records.length === 0 ? (
          <EmptyState title="No executions recorded in this tab">Execute a currently approved simulation from its approval detail page.</EmptyState>
        ) : (
          <div className="execution-list">
            {records.map(({ execution, loadedAt }) => (
              <div className="execution-record" key={execution.executionId}>
                <ExecutionCard execution={execution} />
                <small className="muted">Loaded in this tab {formatDate(loadedAt)}</small>
              </div>
            ))}
          </div>
        )}
      </div>
    </section>
  );
}

function ExecutionHistoryCard({ item }: { item: ToolExecutionHistoryItem }) {
  return (
    <div className="execution-record">
      <ExecutionCard execution={item.execution} />
      <dl className="detail-list">
        <div><dt>Tool</dt><dd>{item.toolKey} · version {item.toolVersion}</dd></div>
        <div><dt>Policy version</dt><dd>{item.policyVersion}</dd></div>
        <div><dt>Agent run</dt><dd>{item.agentRunId ?? "Not linked"}</dd></div>
        <div><dt>Agent configuration</dt><dd>{item.configVersion ?? "Not linked"}</dd></div>
        <div><dt>Executed by membership</dt><dd>{item.executedByMembershipId}</dd></div>
        <div><dt>Correlation ID</dt><dd>{item.correlationId}</dd></div>
      </dl>
    </div>
  );
}

function ExecutionCard({ execution }: { execution: ToolExecution }) {
  return (
    <article className="execution-card">
      <div className="panel-heading">
        <div><h3>Execution {execution.executionId}</h3><p className="muted">Request {execution.requestId}</p></div>
        <StatusBadge value={execution.status} />
      </div>
      <dl className="inline-detail-list">
        <div><dt>Approval</dt><dd>{execution.approvalId}</dd></div>
        <div><dt>Started</dt><dd>{formatDate(execution.startedAt)}</dd></div>
        <div><dt>Completed</dt><dd>{formatDate(execution.completedAt)}</dd></div>
      </dl>
      {execution.result && (
        <div className="simulation-result">
          <strong>Simulation only</strong>
          <p>{execution.result.summary}</p>
          <small>{execution.result.effect}</small>
        </div>
      )}
    </article>
  );
}
