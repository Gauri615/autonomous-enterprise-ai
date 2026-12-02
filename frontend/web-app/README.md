# Enterprise Support Workspace

React + TypeScript web application for the existing Spring Boot support APIs.
The Java backend remains authoritative for authentication, tenant context,
permissions, workflow state, citations, and simulated execution.

## Local development

1. Install Node.js 20 or newer.
2. Start the Spring Boot API on `http://localhost:8080`.
3. Configure the backend OIDC provider and local session cookie as described in
   [Authentication and Identity](../../docs/architecture/AUTHENTICATION_AND_IDENTITY.md).
   The registered local callback is
   `http://localhost:8080/login/oauth2/code/enterprise-oidc`.
4. Copy `.env.example` to `.env.local` if the defaults need changing.
   `API_PROXY_TARGET` configures the Vite server proxy. Keep
   `VITE_API_BASE_URL` empty for the local same-origin proxy.
5. From `frontend/web-app`, run:

   ```powershell
   npm install
   npm run dev
   ```

Open the URL printed by Vite. Browser requests to `/api`, `/oauth2`, and
`/login` are proxied to the backend. No backend CORS relaxation is required.

For deployment, serve the SPA and reverse-proxy the backend routes on the same
origin, or configure a same-origin API base path. The current backend does not
enable cross-origin browser access. Do not put an OIDC client secret, session
cookie, access token, or API credential in a `VITE_` variable.

## Authentication and tenant context

The login link starts the backend OIDC flow at
`/oauth2/authorization/enterprise-oidc`. Spring Security returns to its
configured `/api/v1/auth/session` endpoint after login. The web app opens that
flow in a separate tab and checks `GET /api/v1/auth/session` until the
server-side session is available. The session endpoint returns only the global
`identityPrincipalId`.

The web app then loads
`GET /api/v1/auth/organization-context/options` and lets the user select an
eligible `membershipId` through `PUT /api/v1/auth/organization-context`.
The backend derives the organization, stores the selection in the server
session, and revalidates it for protected operations. `DELETE` on that context
route clears the selection. Authentication by itself does not grant tenant
access.

Every mutating API request first loads `GET /api/v1/auth/csrf` and sends the
returned token using its returned header name. Requests include browser
credentials. Logout uses `POST /api/v1/auth/logout` with CSRF protection.
Authentication state and feature data remain in memory; no token or session
data is stored in browser storage.

## API integration and authorization

See [Frontend Integration](../../docs/architecture/FRONTEND_INTEGRATION.md)
for the implemented routes, API response envelopes, permission mapping, and
known server contract limitations. The client sends only DTO fields accepted
by the current controllers. It does not call FastAPI or MariaDB directly.

The server exposes effective-permission discovery for presentation only.
Navigation is an access path, not an authorization decision.
`GET /api/v1/permissions` supplies
effective permission codes for UI presentation; Java independently checks
every operation. The active-member directory is limited to authorized
organization-wide support readers with assignment permission. API `401`
expires the client session and API `403` is shown as an access-denied state.
The browser never derives permissions from an organization ID or role label.

The client creates an opaque correlation ID per API operation and reuses it
for that operation's CSRF preflight. The ID is diagnostic metadata, not
identity or authorization. Persisted analysis history, grant history, and
tool-execution history are cursor-paginated. Historical citation metadata is
returned only for persisted sources visible to the caller at read time.

## Known feature limits

- Support request priority and free-text search are not exposed by the API.
- There is no role directory or role/grant administration API. The active
  member directory reveals only membership IDs and lifecycle metadata; it
  omits contact details and identity-provider data.
- Grant history is available only to callers with `knowledge:access:manage`.
  Grants have active/revoked states and no modeled expiry.
- Tool-execution history is persisted and paginated, but returns safe
  simulation summaries/provenance rather than raw arguments or internal
  exceptions. Organization-wide history requires `approvals:read` and
  organization-wide support-request read.
- `GET /support-requests/{requestId}/agent-runs/{agentRunId}` returns status;
  `GET /support-requests/{requestId}/analysis-results` returns persisted
  outcomes and currently visible citations. It does not start a new analysis.
- The AI service and tool policy are disabled until configured/enabled by the
  backend. The frontend does not manufacture responses, citations, grants, or
  approvals.

The implementation was intentionally left unbuilt and untested under the
project's consolidated-testing policy. Proposed migrations V1–V6 remain
unapplied; no migration is required for these read APIs. See the
[deployment guide](../../deployment/DEPLOYMENT_GUIDE.md) and architecture
guide for deployment and verification caveats.
