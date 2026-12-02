import {
  BrowserRouter,
  Navigate,
  Route,
  Routes,
  useLocation,
} from "react-router-dom";
import type { ReactNode } from "react";
import { ApiError } from "./api/client";
import { AuthProvider, useAuth } from "./auth/AuthProvider";
import { AppShell } from "./components/AppShell";
import { ErrorNotice, InlineNotice, LoadingState, PageHeader } from "./components/feedback";
import { ToolExecutionHistoryProvider } from "./components/ToolExecutionHistory";
import { AccountPage } from "./pages/AccountPage";
import { ApprovalsPage } from "./pages/ApprovalsPage";
import { DashboardPage } from "./pages/DashboardPage";
import { KnowledgePage } from "./pages/KnowledgePage";
import { LoginPage } from "./pages/LoginPage";
import { OrganizationPage } from "./pages/OrganizationPage";
import { SupportRequestDetailPage } from "./pages/SupportRequestDetailPage";
import { SupportRequestsPage } from "./pages/SupportRequestsPage";
import { ToolExecutionsPage } from "./pages/ToolExecutionsPage";

function HomeRedirect() {
  const { status, organizationContext, hasPermission } = useAuth();
  if (status === "loading") return <LoadingState label="Checking your session…" />;
  if (status === "error") return <SessionError />;
  if (status === "unauthenticated") return <Navigate to="/login" replace />;
  if (!organizationContext) return <Navigate to="/organization" replace />;
  if (hasPermission("support-requests:read:own") || hasPermission("support-requests:read:organization")) {
    return <Navigate to="/dashboard" replace />;
  }
  if (hasPermission("support-requests:create")) return <Navigate to="/support" replace />;
  if (hasPermission("knowledge:documents:read") || hasPermission("knowledge:documents:manage")
    || hasPermission("knowledge:access:manage") || hasPermission("knowledge:retrieve")) {
    return <Navigate to="/knowledge" replace />;
  }
  if (hasPermission("approvals:read") || hasPermission("approvals:create") || hasPermission("approvals:review")) {
    return <Navigate to="/approvals" replace />;
  }
  if (hasPermission("tools:execute")) return <Navigate to="/tool-executions" replace />;
  return <Navigate to="/organization" replace />;
}

function SessionError() {
  const { error, refresh } = useAuth();
  return error ? <ErrorNotice error={error} onRetry={() => void refresh()} /> : null;
}

function ProtectedWorkspace() {
  const { status, organizationContext, error, refresh } = useAuth();
  const location = useLocation();

  if (status === "loading") return <LoadingState label="Checking your session…" />;
  if (status === "unauthenticated") {
    return <Navigate to="/login" replace state={{ from: location.pathname }} />;
  }
  if (status === "error") {
    return error ? <ErrorNotice error={error} onRetry={() => void refresh()} /> : null;
  }
  if (!organizationContext && location.pathname !== "/organization") {
    return <Navigate to="/organization" replace />;
  }
  return (
    <AppShell />
  );
}

function FeaturePermission({ anyOf, children }: { anyOf: string[]; children: ReactNode }) {
  const { hasPermission } = useAuth();
  if (anyOf.some(hasPermission)) return <>{children}</>;
  return (
    <section>
      <PageHeader eyebrow="Access control" title="Feature unavailable" />
      <InlineNotice tone="warning">
        Your active membership does not have a permission for this feature. Contact an organization administrator if access is required.
      </InlineNotice>
    </section>
  );
}

export default function App() {
  return (
    <BrowserRouter>
      <AuthProvider>
        <ToolExecutionHistoryProvider>
          <Routes>
            <Route path="/login" element={<LoginPage />} />
            <Route element={<ProtectedWorkspace />}>
              <Route path="/" element={<HomeRedirect />} />
              <Route path="/dashboard" element={<FeaturePermission anyOf={["support-requests:read:own", "support-requests:read:organization"]}><DashboardPage /></FeaturePermission>} />
              <Route path="/support" element={<FeaturePermission anyOf={["support-requests:read:own", "support-requests:read:organization", "support-requests:create"]}><SupportRequestsPage /></FeaturePermission>} />
              <Route path="/support/:requestId" element={<FeaturePermission anyOf={["support-requests:read:own", "support-requests:read:organization"]}><SupportRequestDetailPage /></FeaturePermission>} />
              <Route path="/knowledge" element={<FeaturePermission anyOf={["knowledge:documents:read", "knowledge:documents:manage", "knowledge:access:manage", "knowledge:retrieve"]}><KnowledgePage /></FeaturePermission>} />
              <Route path="/approvals" element={<FeaturePermission anyOf={["approvals:read"]}><ApprovalsPage /></FeaturePermission>} />
              <Route path="/approvals/:approvalId" element={<FeaturePermission anyOf={["approvals:read", "approvals:review"]}><ApprovalsPage /></FeaturePermission>} />
              <Route path="/tool-executions" element={<FeaturePermission anyOf={["approvals:read"]}><ToolExecutionsPage /></FeaturePermission>} />
              <Route path="/organization" element={<OrganizationPage />} />
              <Route path="/account" element={<AccountPage />} />
              <Route path="*" element={<Navigate to="/" replace />} />
            </Route>
          </Routes>
        </ToolExecutionHistoryProvider>
      </AuthProvider>
    </BrowserRouter>
  );
}
