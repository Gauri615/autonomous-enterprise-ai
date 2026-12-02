import { useEffect, useState } from "react";
import { useSearchParams } from "react-router-dom";
import type { FormEvent } from "react";
import { ApiError } from "../api/client";
import { knowledgeApi } from "../api/endpoints";
import { useAuth } from "../auth/AuthProvider";
import { EmptyState, ErrorNotice, FieldError, InlineNotice, LoadingState, PageHeader, StatusBadge, formatDate } from "../components/feedback";
import type {
  ApiEnvelope,
  KnowledgeAccessMode,
  KnowledgeChunk,
  KnowledgeDocument,
  KnowledgeGrantSummary,
  KnowledgeRetrievalResult,
} from "../types";

type GrantKind = "user" | "role";

export function KnowledgePage() {
  const [searchParams, setSearchParams] = useSearchParams();
  const { hasPermission } = useAuth();
  const canReadDocuments = hasPermission("knowledge:documents:read");
  const canManageDocuments = hasPermission("knowledge:documents:manage");
  const canManageAccess = hasPermission("knowledge:access:manage");
  const canRetrieve = hasPermission("knowledge:retrieve");
  const documentId = searchParams.get("document");
  const [documents, setDocuments] = useState<KnowledgeDocument[]>([]);
  const [nextCursor, setNextCursor] = useState<string | null>(null);
  const [cursorStack, setCursorStack] = useState<Array<string | undefined>>([undefined]);
  const [selectedDocument, setSelectedDocument] = useState<KnowledgeDocument | null>(null);
  const [chunks, setChunks] = useState<KnowledgeChunk[]>([]);
  const [retrievalResults, setRetrievalResults] = useState<KnowledgeRetrievalResult[]>([]);
  const [userGrants, setUserGrants] = useState<KnowledgeGrantSummary[]>([]);
  const [roleGrants, setRoleGrants] = useState<KnowledgeGrantSummary[]>([]);
  const [nextUserGrantCursor, setNextUserGrantCursor] = useState<string | null>(null);
  const [nextRoleGrantCursor, setNextRoleGrantCursor] = useState<string | null>(null);
  const [listLoading, setListLoading] = useState(true);
  const [detailLoading, setDetailLoading] = useState(false);
  const [busy, setBusy] = useState("");
  const [error, setError] = useState<ApiError | null>(null);
  const [success, setSuccess] = useState("");
  const [documentKey, setDocumentKey] = useState("");
  const [revision, setRevision] = useState("1");
  const [newTitle, setNewTitle] = useState("");
  const [newSourceReference, setNewSourceReference] = useState("");
  const [newAccessMode, setNewAccessMode] = useState<KnowledgeAccessMode>("ORGANIZATION_WIDE");
  const [documentTitle, setDocumentTitle] = useState("");
  const [documentSourceReference, setDocumentSourceReference] = useState("");
  const [documentAccessMode, setDocumentAccessMode] = useState<KnowledgeAccessMode>("ORGANIZATION_WIDE");
  const [content, setContent] = useState("");
  const [query, setQuery] = useState("");
  const [targetId, setTargetId] = useState("");
  const [grantKind, setGrantKind] = useState<GrantKind>("user");

  const cursor = cursorStack[cursorStack.length - 1];

  async function loadDocuments() {
    setListLoading(true);
    setError(null);
    try {
      const response = await knowledgeApi.list({ limit: 20, cursor });
      setDocuments(response.data);
      setNextCursor(response.meta.page?.nextCursor ?? null);
    } catch (reason) {
      setError(reason instanceof ApiError ? reason : new ApiError(0, "KNOWLEDGE_LOAD_FAILED", "Knowledge documents could not be loaded."));
    } finally {
      setListLoading(false);
    }
  }

  async function loadGrants(kind: GrantKind, id: string, cursor?: string, append = false) {
    try {
      if (kind === "user") {
        const response = await knowledgeApi.listUserGrants(id, { limit: 20, cursor });
        setUserGrants((current) => append ? [...current, ...response.data] : response.data);
        setNextUserGrantCursor(response.meta.page?.nextCursor ?? null);
      } else {
        const response = await knowledgeApi.listRoleGrants(id, { limit: 20, cursor });
        setRoleGrants((current) => append ? [...current, ...response.data] : response.data);
        setNextRoleGrantCursor(response.meta.page?.nextCursor ?? null);
      }
    } catch (reason) {
      setError(reason instanceof ApiError ? reason : new ApiError(0, "GRANTS_LOAD_FAILED", "Access grants could not be loaded."));
    }
  }

  async function loadDocument(id: string) {
    setDetailLoading(true);
    setError(null);
    setChunks([]);
    setUserGrants([]);
    setRoleGrants([]);
    setNextUserGrantCursor(null);
    setNextRoleGrantCursor(null);
    try {
      let response: ApiEnvelope<KnowledgeDocument>;
      if (canReadDocuments) {
        try {
          response = await knowledgeApi.get(id);
        } catch (reason) {
          if (!(reason instanceof ApiError) || reason.status !== 404 || !canManageDocuments) throw reason;
          response = await knowledgeApi.getStatus(id);
        }
      } else if (canManageDocuments) {
        response = await knowledgeApi.getStatus(id);
      } else {
        throw new ApiError(403, "FORBIDDEN", "Document details are not available to this membership.");
      }
      setSelectedDocument(response.data);
      setDocumentTitle(response.data.title);
      setDocumentSourceReference(response.data.sourceReference ?? "");
      setDocumentAccessMode(response.data.accessMode);
      if (canManageAccess) {
        await Promise.all([
          loadGrants("user", id),
          loadGrants("role", id),
        ]);
      }
    } catch (reason) {
      setSelectedDocument(null);
      setError(reason instanceof ApiError ? reason : new ApiError(0, "DOCUMENT_LOAD_FAILED", "The document is unavailable."));
    } finally {
      setDetailLoading(false);
    }
  }

  useEffect(() => {
    if (canReadDocuments) void loadDocuments();
    else setListLoading(false);
  }, [cursor, canReadDocuments]);

  useEffect(() => {
    if (documentId) void loadDocument(documentId);
    else {
      setSelectedDocument(null);
      setChunks([]);
      setUserGrants([]);
      setRoleGrants([]);
    }
  }, [documentId]);

  function showDocument(id: string) {
    setSearchParams({ document: id });
  }

  function operationStarted() {
    setError(null);
    setSuccess("");
  }

  async function createDocument(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    operationStarted();
    setBusy("create");
    try {
      const response = await knowledgeApi.create({
        documentKey: documentKey.trim(),
        revision: Number(revision),
        title: newTitle.trim(),
        sourceReference: newSourceReference.trim() || null,
        accessMode: newAccessMode,
      });
      setSuccess("Document registered. Add plain-text content when ready.");
      setDocumentKey("");
      setRevision("1");
      if (canReadDocuments) await loadDocuments();
      showDocument(response.data.documentId);
    } catch (reason) {
      setError(reason instanceof ApiError ? reason : new ApiError(0, "DOCUMENT_CREATE_FAILED", "The document could not be registered."));
    } finally {
      setBusy("");
    }
  }

  async function updateMetadata(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (!selectedDocument) return;
    operationStarted();
    setBusy("update");
    try {
      const response = await knowledgeApi.update(selectedDocument.documentId, {
        title: documentTitle.trim(),
        sourceReference: documentSourceReference.trim() || null,
        accessMode: documentAccessMode,
      });
      setSelectedDocument(response.data);
      setSuccess("Document metadata updated.");
      if (canReadDocuments) await loadDocuments();
    } catch (reason) {
      setError(reason instanceof ApiError ? reason : new ApiError(0, "DOCUMENT_UPDATE_FAILED", "Document metadata could not be updated."));
    } finally {
      setBusy("");
    }
  }

  async function ingest(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (!selectedDocument) return;
    operationStarted();
    setBusy("ingest");
    try {
      const response = await knowledgeApi.ingest(selectedDocument.documentId, content);
      setSelectedDocument(response.data);
      setContent("");
      setSuccess("Plain-text ingestion completed.");
      if (canReadDocuments) await loadDocuments();
    } catch (reason) {
      setError(reason instanceof ApiError ? reason : new ApiError(0, "INGESTION_FAILED", "Document content could not be ingested."));
    } finally {
      setBusy("");
    }
  }

  async function loadChunks() {
    if (!selectedDocument) return;
    operationStarted();
    setBusy("chunks");
    try {
      const response = await knowledgeApi.chunks(selectedDocument.documentId);
      setChunks(response.data);
    } catch (reason) {
      setError(reason instanceof ApiError ? reason : new ApiError(0, "CHUNKS_LOAD_FAILED", "Visible document chunks could not be loaded."));
    } finally {
      setBusy("");
    }
  }

  async function refreshStatus() {
    if (!selectedDocument) return;
    operationStarted();
    setBusy("status");
    try {
      const response = await knowledgeApi.getStatus(selectedDocument.documentId);
      setSelectedDocument(response.data);
    } catch (reason) {
      setError(reason instanceof ApiError ? reason : new ApiError(0, "STATUS_LOAD_FAILED", "Document status could not be refreshed."));
    } finally {
      setBusy("");
    }
  }

  async function archive() {
    if (!selectedDocument || !window.confirm("Archive this document? The backend will make it unavailable for future retrieval.")) return;
    operationStarted();
    setBusy("archive");
    try {
      const response = await knowledgeApi.archive(selectedDocument.documentId);
      setSelectedDocument(response.data);
      setChunks([]);
      setSuccess("Document archived.");
      if (canReadDocuments) await loadDocuments();
    } catch (reason) {
      setError(reason instanceof ApiError ? reason : new ApiError(0, "ARCHIVE_FAILED", "The document could not be archived."));
    } finally {
      setBusy("");
    }
  }

  async function retrieve(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    operationStarted();
    setBusy("retrieve");
    setRetrievalResults([]);
    try {
      const response = await knowledgeApi.retrieve(query.trim(), 10);
      setRetrievalResults(response.data);
    } catch (reason) {
      setError(reason instanceof ApiError ? reason : new ApiError(0, "RETRIEVAL_FAILED", "Knowledge retrieval could not be completed."));
    } finally {
      setBusy("");
    }
  }

  async function createGrant(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (!selectedDocument) return;
    operationStarted();
    setBusy("grant");
    try {
      if (grantKind === "user") {
        await knowledgeApi.grantUser(selectedDocument.documentId, targetId.trim());
      } else {
        await knowledgeApi.grantRole(selectedDocument.documentId, targetId.trim());
      }
      setTargetId("");
      setSuccess(`${grantKind === "user" ? "Membership" : "Role"} grant saved.`);
      await Promise.all([
        loadGrants("user", selectedDocument.documentId),
        loadGrants("role", selectedDocument.documentId),
      ]);
    } catch (reason) {
      setError(reason instanceof ApiError ? reason : new ApiError(0, "GRANT_FAILED", "Access could not be granted."));
    } finally {
      setBusy("");
    }
  }

  async function revokeGrant(kind: GrantKind, grantId: string) {
    if (!selectedDocument) return;
    operationStarted();
    setBusy(`revoke-${grantId}`);
    try {
      if (kind === "user") {
        await knowledgeApi.revokeUserGrant(selectedDocument.documentId, grantId);
      } else {
        await knowledgeApi.revokeRoleGrant(selectedDocument.documentId, grantId);
      }
      setSuccess("Access grant revoked.");
      await Promise.all([
        loadGrants("user", selectedDocument.documentId),
        loadGrants("role", selectedDocument.documentId),
      ]);
    } catch (reason) {
      setError(reason instanceof ApiError ? reason : new ApiError(0, "REVOKE_FAILED", "The access grant could not be revoked."));
    } finally {
      setBusy("");
    }
  }

  return (
    <section>
      <PageHeader
        eyebrow="Permission-filtered content"
        title="Knowledge base"
        description="Document lists, retrieval results, and chunks are limited by the active membership’s backend permissions."
      />
      {error && <ErrorNotice error={error} onRetry={() => documentId ? void loadDocument(documentId) : void loadDocuments()} />}
      {success && <InlineNotice tone="success">{success}</InlineNotice>}

      <div className="knowledge-grid">
        <div className="knowledge-main">
          {canReadDocuments && <div className="panel">
            <div className="panel-heading">
              <div><h2>Visible documents</h2><p className="muted">Restricted documents appear only when the backend grants access.</p></div>
              <button className="button button-tertiary" onClick={() => void loadDocuments()} disabled={listLoading}>Refresh</button>
            </div>
            {listLoading ? <LoadingState label="Loading visible documents…" /> : documents.length === 0 ? (
              <EmptyState title="No visible documents">There may be no active documents, or your membership may not have document-read access.</EmptyState>
            ) : (
              <div className="request-table">
                {documents.map((document) => (
                  <button
                    className={`document-row${document.documentId === documentId ? " document-row-active" : ""}`}
                    key={document.documentId}
                    onClick={() => showDocument(document.documentId)}
                  >
                    <span className="request-row-main">
                      <strong>{document.title}</strong>
                      <small>{document.documentKey} · revision {document.revision} · {document.accessMode.replaceAll("_", " ").toLowerCase()}</small>
                    </span>
                    <StatusBadge value={document.status} />
                  </button>
                ))}
              </div>
            )}
            <div className="pagination-row">
              <button className="button button-tertiary" onClick={() => setCursorStack((current) => current.length > 1 ? current.slice(0, -1) : current)} disabled={listLoading || cursorStack.length <= 1}>Previous</button>
              <span className="muted">Page {cursorStack.length}</span>
              <button className="button button-tertiary" onClick={() => nextCursor && setCursorStack((current) => [...current, nextCursor])} disabled={listLoading || !nextCursor}>Next</button>
            </div>
          </div>}

          {canRetrieve && <div className="panel">
            <h2>Permission-filtered retrieval</h2>
            <p className="muted">This sends a query to the Java API. Only authorized results returned by the backend are displayed.</p>
            <form className="retrieval-form" onSubmit={(event) => void retrieve(event)}>
              <label className="form-field grow-field">
                <span>Search phrase</span>
                <input value={query} onChange={(event) => setQuery(event.target.value)} maxLength={1000} required />
              </label>
              <button className="button button-primary" type="submit" disabled={busy === "retrieve"}>{busy === "retrieve" ? "Searching…" : "Retrieve"}</button>
            </form>
            {retrievalResults.length > 0 && (
              <div className="retrieval-results">
                <h3>Authorized results</h3>
                {retrievalResults.map((result) => (
                  <article className="citation-card" key={`${result.documentId}-${result.chunkId}`}>
                    <div className="panel-heading">
                      <strong>{result.title}</strong>
                      <button className="button button-small button-tertiary" onClick={() => showDocument(result.documentId)}>Document details</button>
                    </div>
                    <span>{result.documentKey} · revision {result.revision} · chunk {result.chunkNumber}</span>
                    <p className="body-copy pre-wrap">{result.content}</p>
                    <code>Document {result.documentId} · Chunk {result.chunkId}</code>
                  </article>
                ))}
              </div>
            )}
          </div>}

          {canManageDocuments && <div className="panel">
            <h2>Register a document</h2>
            <p className="muted">The API supports metadata registration followed by plain-text ingestion.</p>
            <form className="form-grid" onSubmit={(event) => void createDocument(event)}>
              <label className="form-field">
                <span>Document key</span>
                <input value={documentKey} onChange={(event) => setDocumentKey(event.target.value)} maxLength={100} pattern="[!-~]{1,100}" required />
                <FieldError error={error} field="documentKey" />
              </label>
              <label className="form-field">
                <span>Revision</span>
                <input type="number" value={revision} onChange={(event) => setRevision(event.target.value)} min={1} step={1} required />
                <FieldError error={error} field="revision" />
              </label>
              <label className="form-field span-two">
                <span>Title</span>
                <input value={newTitle} onChange={(event) => setNewTitle(event.target.value)} maxLength={255} required />
                <FieldError error={error} field="title" />
              </label>
              <label className="form-field span-two">
                <span>Source reference (optional)</span>
                <input value={newSourceReference} onChange={(event) => setNewSourceReference(event.target.value)} maxLength={1000} />
              </label>
              <label className="form-field">
                <span>Access mode</span>
                <select value={newAccessMode} onChange={(event) => setNewAccessMode(event.target.value as KnowledgeAccessMode)}>
                  <option value="ORGANIZATION_WIDE">Organization-wide</option>
                  <option value="RESTRICTED">Restricted</option>
                </select>
              </label>
              <button className="button button-primary align-end" type="submit" disabled={busy === "create"}>{busy === "create" ? "Registering…" : "Register document"}</button>
            </form>
          </div>}
        </div>

        <aside className="knowledge-detail">
          {!documentId ? (
            <div className="panel"><EmptyState title="Select a document">Choose an item from the visible list or open an evidence citation.</EmptyState></div>
          ) : detailLoading ? (
            <LoadingState label="Loading document details…" />
          ) : !selectedDocument ? (
            <div className="panel"><EmptyState title="Document unavailable">The document may not exist or may not be visible to this membership.</EmptyState></div>
          ) : (
            <>
              <article className="panel">
                <div className="panel-heading">
                  <div><h2>{selectedDocument.title}</h2><p className="muted">{selectedDocument.documentKey} · revision {selectedDocument.revision}</p></div>
                  <StatusBadge value={selectedDocument.status} />
                </div>
                <dl className="detail-list">
                  <div><dt>Access</dt><dd>{selectedDocument.accessMode.replaceAll("_", " ").toLowerCase()}</dd></div>
                  <div><dt>Source</dt><dd>{selectedDocument.sourceReference ?? "—"}</dd></div>
                  <div><dt>Curated by membership</dt><dd><code>{selectedDocument.curatedByMembershipId ?? "—"}</code></dd></div>
                  <div><dt>Updated</dt><dd>{formatDate(selectedDocument.updatedAt)}</dd></div>
                </dl>
                <div className="button-row">
                  {canManageDocuments && <button className="button button-tertiary" onClick={() => void refreshStatus()} disabled={busy === "status"}>Refresh processing status</button>}
                  {canReadDocuments && <button className="button button-tertiary" onClick={() => void loadChunks()} disabled={busy === "chunks"}>Load visible chunks</button>}
                  {canManageDocuments && <button className="button button-danger" onClick={() => void archive()} disabled={busy === "archive" || selectedDocument.status === "archived"}>Archive</button>}
                </div>
                {chunks.length > 0 && (
                  <div className="chunk-list">
                    <h3>Visible chunks ({chunks.length})</h3>
                    {chunks.map((chunk) => (
                      <article className="chunk-card" key={chunk.chunkId}>
                        <strong>Chunk {chunk.chunkNumber}</strong>
                        <code>{chunk.chunkId}</code>
                        <p className="body-copy pre-wrap">{chunk.content}</p>
                      </article>
                    ))}
                  </div>
                )}
              </article>
              {canManageDocuments && <article className="panel">
                <h3>Update metadata</h3>
                <form className="stack-form" onSubmit={(event) => void updateMetadata(event)}>
                  <label className="form-field"><span>Title</span><input value={documentTitle} onChange={(event) => setDocumentTitle(event.target.value)} maxLength={255} required /></label>
                  <label className="form-field"><span>Source reference</span><input value={documentSourceReference} onChange={(event) => setDocumentSourceReference(event.target.value)} maxLength={1000} /></label>
                  <label className="form-field">
                    <span>Access mode</span>
                    <select value={documentAccessMode} onChange={(event) => setDocumentAccessMode(event.target.value as KnowledgeAccessMode)}>
                      <option value="ORGANIZATION_WIDE">Organization-wide</option>
                      <option value="RESTRICTED">Restricted</option>
                    </select>
                  </label>
                  <button className="button button-secondary" type="submit" disabled={busy === "update" || selectedDocument.status === "archived"}>Save metadata</button>
                </form>
              </article>}
              {canManageAccess && selectedDocument.accessMode === "RESTRICTED" && (
                <article className="panel">
                  <h3>Access grants</h3>
                  <p className="muted">Existing and revoked grants are loaded from the tenant-scoped API. The current model records revocation, but does not define grant expiry.</p>
                  <form className="stack-form" onSubmit={(event) => void createGrant(event)}>
                    <label className="form-field">
                      <span>Grant type</span>
                      <select value={grantKind} onChange={(event) => setGrantKind(event.target.value as GrantKind)}>
                        <option value="user">Membership</option>
                        <option value="role">Role</option>
                      </select>
                    </label>
                    <label className="form-field">
                      <span>{grantKind === "user" ? "Target membership ID" : "Target role ID"}</span>
                      <input value={targetId} onChange={(event) => setTargetId(event.target.value)} required />
                    </label>
                    <button className="button button-secondary" type="submit" disabled={busy === "grant" || selectedDocument.status === "archived"}>Grant access</button>
                  </form>
                  {userGrants.length > 0 && (
                    <div className="grant-list">
                      {userGrants.map((grant) => (
                        <div className="grant-row" key={grant.grantId}>
                          <div><strong>Membership grant</strong><small>{grant.targetId} · grant {grant.status.toLowerCase()} · membership {grant.targetStatus.toLowerCase()}</small></div>
                          {grant.status === "ACTIVE" && (
                            <button className="button button-small button-danger" onClick={() => void revokeGrant("user", grant.grantId)} disabled={busy === `revoke-${grant.grantId}`}>Revoke</button>
                          )}
                        </div>
                      ))}
                    </div>
                  )}
                  {nextUserGrantCursor && <button className="button button-tertiary" onClick={() => void loadGrants("user", selectedDocument.documentId, nextUserGrantCursor, true)}>Load more membership grants</button>}
                  {roleGrants.length > 0 && (
                    <div className="grant-list">
                      {roleGrants.map((grant) => (
                        <div className="grant-row" key={grant.grantId}>
                          <div><strong>Role grant</strong><small>{grant.targetId} · grant {grant.status.toLowerCase()} · role {grant.targetStatus.toLowerCase()}</small></div>
                          {grant.status === "ACTIVE" && (
                            <button className="button button-small button-danger" onClick={() => void revokeGrant("role", grant.grantId)} disabled={busy === `revoke-${grant.grantId}`}>Revoke</button>
                          )}
                        </div>
                      ))}
                    </div>
                  )}
                  {nextRoleGrantCursor && <button className="button button-tertiary" onClick={() => void loadGrants("role", selectedDocument.documentId, nextRoleGrantCursor, true)}>Load more role grants</button>}
                </article>
              )}
              {canManageDocuments && <article className="panel">
                <h3>Plain-text ingestion</h3>
                <p className="muted">Content is sent directly to the authorized Java API and is not written to browser storage or logs.</p>
                <form className="stack-form" onSubmit={(event) => void ingest(event)}>
                  <label className="form-field">
                    <span>Document text (up to 400,000 characters)</span>
                    <textarea value={content} onChange={(event) => setContent(event.target.value)} maxLength={400000} rows={7} required />
                  </label>
                  <button className="button button-primary" type="submit" disabled={busy === "ingest" || selectedDocument.status === "archived"}>{busy === "ingest" ? "Ingesting…" : "Ingest text"}</button>
                </form>
              </article>}
            </>
          )}
        </aside>
      </div>
    </section>
  );
}
