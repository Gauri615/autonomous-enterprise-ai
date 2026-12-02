import { useState } from "react";
import { ApiError } from "../api/client";
import { useAuth } from "../auth/AuthProvider";
import { ErrorNotice, LoadingState, PageHeader } from "../components/feedback";

export function OrganizationPage() {
  const { memberships, organizationContext, selectOrganization, clearOrganization, refresh } = useAuth();
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<ApiError | null>(null);

  async function choose(membershipId: string) {
    setBusy(true);
    setError(null);
    try {
      await selectOrganization(membershipId);
    } catch (reason) {
      setError(reason instanceof ApiError ? reason : new ApiError(0, "CONTEXT_FAILED", "Organization context could not be changed."));
    } finally {
      setBusy(false);
    }
  }

  async function clear() {
    setBusy(true);
    setError(null);
    try {
      await clearOrganization();
    } catch (reason) {
      setError(reason instanceof ApiError ? reason : new ApiError(0, "CONTEXT_FAILED", "Organization context could not be cleared."));
    } finally {
      setBusy(false);
    }
  }

  return (
    <section>
      <PageHeader
        eyebrow="Tenant scope"
        title="Organization context"
        description="Choose an active membership. The server validates ownership and membership status before selecting it."
        actions={organizationContext ? (
          <button className="button button-secondary" onClick={() => void clear()} disabled={busy}>
            Clear context
          </button>
        ) : undefined}
      />
      {error && <ErrorNotice error={error} onRetry={() => void refresh()} />}
      {busy && <LoadingState label="Updating organization context…" />}
      <div className="panel">
        <div className="panel-heading">
          <div>
            <h2>Eligible memberships</h2>
            <p className="muted">Only memberships returned by the authenticated backend are selectable.</p>
          </div>
          <button className="button button-tertiary" onClick={() => void refresh(true)} disabled={busy}>
            Refresh list
          </button>
        </div>
        {memberships.length === 0 ? (
          <div className="empty-state">
            <h3>No eligible organization memberships</h3>
            <p className="muted">Ask an organization administrator to provision an active membership. Login does not grant tenant access.</p>
          </div>
        ) : (
          <div className="membership-list">
            {memberships.map((membership) => {
              const selected = organizationContext?.membershipId === membership.membershipId;
              return (
                <article className={`membership-row${selected ? " membership-row-selected" : ""}`} key={membership.membershipId}>
                  <div>
                    <h3>{membership.organizationName}</h3>
                    <p className="muted">Membership ID: <code>{membership.membershipId}</code></p>
                    <p className="muted">Organization ID: <code>{membership.organizationId}</code></p>
                  </div>
                  <button
                    className={selected ? "button button-secondary" : "button button-primary"}
                    onClick={() => void choose(membership.membershipId)}
                    disabled={busy || selected}
                    aria-pressed={selected}
                  >
                    {selected ? "Current context" : "Select organization"}
                  </button>
                </article>
              );
            })}
          </div>
        )}
      </div>
      <p className="page-footnote">
        The browser sends only the selected membership ID. The backend resolves the organization and revalidates the membership for each protected operation.
      </p>
    </section>
  );
}
