import { useState } from "react";
import { useNavigate } from "react-router-dom";
import { ApiError } from "../api/client";
import { useAuth } from "../auth/AuthProvider";
import { ErrorNotice, PageHeader } from "../components/feedback";

export function AccountPage() {
  const { session, organizationContext, logout, refresh } = useAuth();
  const navigate = useNavigate();
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<ApiError | null>(null);

  async function signOut() {
    setBusy(true);
    setError(null);
    try {
      await logout();
      navigate("/login", { replace: true });
    } catch (reason) {
      setError(reason instanceof ApiError ? reason : new ApiError(0, "LOGOUT_FAILED", "Sign-out could not be completed."));
    } finally {
      setBusy(false);
    }
  }

  return (
    <section>
      <PageHeader
        eyebrow="Identity"
        title="Account and session"
        description="The API exposes a server-managed OIDC session, not profile data or bearer tokens."
      />
      {error && <ErrorNotice error={error} onRetry={() => void refresh()} />}
      <div className="panel narrow-panel">
        <dl className="detail-list">
          <div><dt>Identity principal</dt><dd><code>{session?.identityPrincipalId ?? "Unavailable"}</code></dd></div>
          <div><dt>Organization context</dt><dd>{organizationContext?.organizationName ?? "Not selected"}</dd></div>
          <div><dt>Membership ID</dt><dd><code>{organizationContext?.membershipId ?? "—"}</code></dd></div>
        </dl>
        <div className="button-row">
          <button className="button button-secondary" onClick={() => void refresh()} disabled={busy}>Refresh session</button>
          <button className="button button-danger" onClick={() => void signOut()} disabled={busy}>
            {busy ? "Signing out…" : "Sign out"}
          </button>
        </div>
      </div>
      <p className="page-footnote">Session cookies are HttpOnly. This frontend does not persist authentication data in browser storage.</p>
    </section>
  );
}
