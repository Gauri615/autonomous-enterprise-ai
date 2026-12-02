# Authentication and Identity Architecture

## Status and scope

The backend implements optional provider-agnostic OpenID Connect (OIDC) authorization-code login using Spring Security OAuth2 Client, authenticated organization-membership selection, and reusable tenant-scoped RBAC checks. OIDC is disabled until configured. This is not a production-readiness or security-certification claim. The React frontend includes login/session handling, but neither backend nor frontend implements role/permission administration, MFA policy, account recovery, identity linking, or organization-membership administration screens.

## Login and identity resolution

1. The browser starts login at `/oauth2/authorization/enterprise-oidc`. Spring Security discovers the configured provider using its issuer metadata and redirects the browser through the OIDC authorization-code flow.
2. Spring Security validates the provider response and standard OIDC token requirements, including issuer and subject. The application does not accept an issuer, subject, email, organization, or principal identifier from request fields or headers.
3. The application resolves the exact, case-sensitive issuer and subject pair using the existing `OidcIssuer` and `ExternalSubject` value objects and `ExternalIdentity` unique key. Email is not an identity key.
4. If the pair is not known, the application transactionally creates an active global `IdentityPrincipal` and linked `ExternalIdentity`. Concurrent provisioning relies on the existing unique issuer/subject constraint and re-resolves the winning row. No `OrganizationMembership` or role is created.
5. A previously unlinked identity and an identity bound to a disabled principal are rejected. Login does not silently re-link an identity.
6. Successful login creates a server-side session, records a minimized platform-scoped `identity.authenticated` audit event for the verified identity principal, and redirects to `/api/v1/auth/session`. This endpoint returns the global `identityPrincipalId` only; authentication alone does not grant organization access. A first verified identity provisioning also records a separate platform service audit event. There is no platform audit-read API.

Authentication and authorization remain separate. `GET /api/v1/auth/organization-context/options` lists only the authenticated principal's active memberships in active organizations. `PUT /api/v1/auth/organization-context` accepts a membership ID as a selector, verifies that it belongs to the authenticated principal and is active, then stores only that membership ID in the server-side session. The membership ID is not itself authority; the organization ID is never accepted as a selection input. `GET` resolves the selected membership again, and `DELETE` clears it. Pending, suspended, revoked memberships, disabled principals, and inactive organizations are denied. A principal without an eligible membership has no tenant access.

Tenant operations must use the resolved `OrganizationContext` and `TenantAuthorizationService.requirePermission(context, permissionKey)`. The authorization service revalidates the principal, selected membership, organization, and same-organization role/permission grants before allowing an operation. It does not accept an organization ID or principal ID alone as authorization. Controllers and services must scope resource reads and writes by the context organization and resource ID; an opaque resource ID is never sufficient. Support request/message, knowledge, approval, simulated-tool, and tenant audit endpoints use these checks; audit reads require `audit:read`, and the audit list uses a bounded cursor tied to the selected context. `GET /api/v1/permissions` returns effective permission codes for UI presentation only; the server repeats authorization for every operation. Approval/tool application code exists but requires configured tenant policy and permission grants and remains subject to consolidated testing and unapplied V5/V6 migrations. Platform audit reads and membership/RBAC mutation APIs are not implemented.

`OrganizationContextFilter` applies to every non-authentication API route: it rejects requests without an eligible session-selected membership and exposes only the revalidated context as a server-side request attribute. Authentication, CSRF, login-failure, and metadata routes are excluded so users can establish or clear context. Protected business handlers must still invoke the explicit permission check; context presence alone is not permission.

The RBAC persistence model follows the documented tenant-scoped `Role`, global `PermissionCatalog`, `MembershipRole`, and `RolePermission` entities. Evaluation is default-deny and allow-only: a permission requires active role/permission grants, an active role and catalog entry, and the active principal/membership/organization context. Proposed V1–V6 migrations remain unapplied; the application does not seed tenant role mappings or grants. Broader role policy and RBAC administration remain separate. OIDC authorities are not treated as application roles.

## Session, CSRF, and errors

- Session creation is `IF_REQUIRED`; Spring Security migrates the session identifier on authentication to prevent session fixation.
- The default session timeout is 30 minutes. Session cookies are HttpOnly, Secure, and SameSite=Lax by default. `SESSION_COOKIE_SECURE=false` is for local HTTP development only.
- CSRF protection remains enabled. `GET /api/v1/auth/csrf` returns the request token and header name for browser clients. State-changing session endpoints, including `POST /api/v1/auth/logout`, require a valid token.
- The selected organization membership ID is stored in the server-side session, not a client-writable token or organization header. Membership, principal, and organization lifecycle are rechecked when resolving or authorizing organization context; stale/invalid context is denied.
- Logout invalidates the current HTTP session and clears its authentication. Authentication failures redirect to a generic response that does not expose provider errors or identity state.
- Protected API requests receive the standard JSON error shape with safe 401/403 messages. Provider or identity-store outages return a generic 503. Correlation IDs and API security headers are applied before Spring Security so they remain present on denied responses.
- Request logging records method, route, status, duration, and correlation ID only. It does not record request bodies, query strings, tokens, or authorization headers.

## Configuration

OIDC configuration is supplied externally; no provider, client identifier, or secret is hardcoded:

| Environment variable | Required when enabled | Purpose |
|---|---:|---|
| `OIDC_ENABLED` | Yes | Enable provider discovery and OAuth2 login; defaults to `false`. |
| `OIDC_ISSUER_URI` | Yes | Exact HTTPS issuer URL supporting OIDC discovery. |
| `OIDC_CLIENT_ID` | Yes | Provider-registered client identifier. |
| `OIDC_CLIENT_SECRET` | Yes | Confidential-client secret from local/deployment secret storage. |
| `SESSION_TIMEOUT` | No | Session lifetime; defaults to `30m`. |
| `SESSION_COOKIE_SECURE` | No | Cookie Secure flag; defaults to `true`. |
| `SESSION_COOKIE_SAME_SITE` | No | SameSite policy; defaults to `lax`. |

Register the provider callback URI as `https://<api-host>/login/oauth2/code/enterprise-oidc`. Local HTTP development may use `http://localhost:8080/login/oauth2/code/enterprise-oidc` only with the Secure cookie flag explicitly disabled. Never log or commit client secrets, tokens, or session credentials.

## Persistence and verification boundaries

This implementation reuses the identity and membership entities and adds the architecture-defined RBAC, support request/message, knowledge, agent-run, approval, simulated-tool, and audit entities. V1–V6 have not been applied to MariaDB 10.11.16; Milestone 11 adds no schema change and proposes no V7. No XAMPP connection, SQL execution, or database data/permission change was made. Consolidated tests and MariaDB verification are deferred; no compatibility claim is made.

Provider metadata discovery, redirect URI registration, TLS termination, secret rotation, session-store behavior across multiple application instances, provider MFA policy, operational rate limiting, role/permission provisioning, grant-administration security, and non-support/non-knowledge business-resource endpoint enforcement remain deployment or future-work concerns. No membership or cross-organization authorization policy is implied by successful login.
