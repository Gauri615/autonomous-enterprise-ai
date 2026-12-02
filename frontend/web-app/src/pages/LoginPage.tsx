import { useEffect } from "react";
import { Navigate } from "react-router-dom";
import { apiUrl } from "../api/client";
import { useAuth } from "../auth/AuthProvider";
import { ErrorNotice, LoadingState } from "../components/feedback";

export function LoginPage() {
  const { status, organizationContext, error, refresh } = useAuth();

  useEffect(() => {
    if (status !== "unauthenticated") return;
    const timer = window.setInterval(() => void refresh(true), 2500);
    return () => window.clearInterval(timer);
  }, [status, refresh]);

  if (status === "loading") return <LoadingState label="Checking your sign-in…" />;
  if (status === "error") {
    return (
      <div className="login-screen">
        <ErrorNotice error={error!} onRetry={() => void refresh()} />
      </div>
    );
  }
  if (status === "authenticated") {
    return <Navigate to={organizationContext ? "/dashboard" : "/organization"} replace />;
  }

  return (
    <main className="login-screen">
      <section className="login-card">
        <div className="login-brand">
          <span className="brand-mark" aria-hidden="true">EA</span>
          <div>
            <p className="eyebrow">Autonomous Enterprise AI</p>
            <h1>IT Support Workspace</h1>
          </div>
        </div>
        <p className="page-description">
          Sign in through your organization’s configured identity provider. Your session is managed by Spring Security.
        </p>
        <a
          className="button button-primary button-wide"
          href={apiUrl("/oauth2/authorization/enterprise-oidc")}
          target="_blank"
          rel="noopener noreferrer"
        >
          Continue with organization SSO
        </a>
        <p className="muted login-help">
          Complete sign-in in the new tab. This page checks the server session and will continue automatically.
        </p>
        <button className="button button-secondary button-wide" onClick={() => void refresh()}>
          Check session now
        </button>
        <p className="login-footnote">
          OIDC must be enabled and configured on the backend. No password or access token is collected by this app.
        </p>
      </section>
    </main>
  );
}
