import { NavLink, Outlet } from "react-router-dom";
import { useAuth } from "../auth/AuthProvider";

const navigation = [
  { to: "/dashboard", label: "Dashboard", permissions: ["support-requests:read:own", "support-requests:read:organization"] },
  { to: "/support", label: "Support requests", permissions: ["support-requests:read:own", "support-requests:read:organization", "support-requests:create"] },
  { to: "/knowledge", label: "Knowledge base", permissions: ["knowledge:documents:read", "knowledge:documents:manage", "knowledge:access:manage", "knowledge:retrieve"] },
  { to: "/approvals", label: "Approvals", permissions: ["approvals:read"] },
  { to: "/tool-executions", label: "Tool executions", permissions: ["approvals:read"] },
  { to: "/organization", label: "Organization context", permissions: [] },
  { to: "/account", label: "Account / session", permissions: [] },
];

export function AppShell() {
  const { organizationContext, permissions } = useAuth();
  const visibleNavigation = navigation.filter((item) =>
    item.permissions.length === 0 || item.permissions.some((permission) => permissions.includes(permission)),
  );

  return (
    <div className="app-shell">
      <aside className="sidebar">
        <NavLink className="brand" to="/organization" aria-label="Enterprise Support home">
          <span className="brand-mark" aria-hidden="true">EA</span>
          <span>
            <strong>Enterprise AI</strong>
            <small>IT Support Workspace</small>
          </span>
        </NavLink>
        <nav className="primary-nav" aria-label="Primary navigation">
          {visibleNavigation.map((item) => (
            <NavLink
              key={item.to}
              to={item.to}
              className={({ isActive }) => `nav-link${isActive ? " nav-link-active" : ""}`}
            >
              {item.label}
            </NavLink>
          ))}
        </nav>
        <div className="sidebar-footer">
          <span className="connection-dot" aria-hidden="true" />
          <span>{permissions.length ? "Backend-authorized workspace" : "No workspace permissions"}</span>
        </div>
      </aside>
      <div className="workspace">
        <header className="topbar">
          <div className="topbar-context">
            <span className="eyebrow">Active organization</span>
            <strong>{organizationContext?.organizationName ?? "Not selected"}</strong>
          </div>
          {organizationContext && (
            <span className="membership-chip" title={`Membership ${organizationContext.membershipId}`}>
              Membership active
            </span>
          )}
        </header>
        <main className="main-content">
          <Outlet />
        </main>
      </div>
    </div>
  );
}
