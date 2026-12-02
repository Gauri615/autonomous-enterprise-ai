# Frontend Integration

## Overview

`frontend/web-app` is a React + TypeScript single-page application built with
Vite, React Router, Axios, and Tailwind CSS. Its typed API client uses the
existing Spring Boot `/api/v1` browser API. Java remains authoritative for
authentication, tenant membership, RBAC, resource visibility, lifecycle,
citations, approvals, and tool execution.

The UI uses in-memory React state only. It does not store passwords, OIDC
tokens, session identifiers, or retrieved content in `localStorage` or
`sessionStorage`. Model and knowledge text is rendered as text, never as
untrusted HTML.

## Local configuration

From `frontend/web-app`, use Node.js 20 or newer:

```powershell
npm install
npm run dev
```

Copy `.env.example` to `.env.local` when a different local API target is
required:

| Variable | Purpose |
|---|---|
| `API_PROXY_TARGET` | Vite development-server proxy target; defaults to `http://localhost:8080`. It is not exposed to browser code. |
| `VITE_API_BASE_URL` | Optional same-origin API base path/origin. Leave empty for the Vite proxy. Do not point the browser at a separate origin unless deployment supplies same-origin routing; the backend currently has no CORS configuration. |

Use the backend's local OIDC configuration and callback registration at
`http://localhost:8080/login/oauth2/code/enterprise-oidc`. The backend defaults
OIDC and the AI service to disabled. Configure provider secrets only in backend
environment/secrets, not in this frontend. For local plain HTTP only, the
backend documentation permits `SESSION_COOKIE_SECURE=false`; use secure,
HttpOnly cookies in deployed environments.

Vite proxies `/api`, `/oauth2`, and `/login`. This keeps API fetches same-origin
to the frontend and avoids weakening backend CORS policy. The OIDC flow uses
the actual backend path `/oauth2/authorization/enterprise-oidc`; successful
login currently redirects to the JSON session endpoint
`/api/v1/auth/session`. The web app opens SSO in a separate tab and polls the
session endpoint, then loads eligible organization memberships and the
effective permissions for the selected context.

## Session, CSRF, and organization context

- `GET /api/v1/auth/session` returns `{ "identityPrincipalId": "<uuid>" }`.
- `GET /api/v1/auth/csrf` returns `headerName`, `parameterName`, and `token`.
  The client uses the exact returned header name for state-changing requests.
- `POST /api/v1/auth/logout` invalidates the server session and requires CSRF.
- `GET /api/v1/auth/organization-context/options` returns membership options
  with `membershipId`, `organizationId`, and `organizationName`.
- `GET /api/v1/auth/organization-context` returns the selected context or a
  missing/invalid-context error.
- `PUT /api/v1/auth/organization-context` accepts only `{ "membershipId" }`;
  `DELETE` on the same route clears it.

The organization ID displayed by the browser is informational only. Selecting
a membership ID does not itself authorize a request; Spring resolves and
revalidates ownership, lifecycle, tenant, and permission on the server.

`GET /api/v1/permissions` returns the selected context's effective permission
codes. The UI uses those codes to hide or disable irrelevant navigation and
actions, but they are presentation hints only: Java rechecks permissions,
membership state, resource ownership, and tenant scope for each request.
`GET /api/v1/organization-memberships?limit=&cursor=` returns only active
membership IDs for authorized organization-wide support readers who may
assign requests; it does not disclose identity-provider data or contact
details.

The API generally wraps business resources as `{ data, meta }`; authentication
responses are direct DTOs. `401` expires the client session; `403` is shown as
an authorization failure; validation/conflict responses retain the backend's
safe error code, message, correlation ID, and field errors. The UI never
renders server stack traces. The client generates an opaque correlation ID per
API operation and reuses it for the operation's CSRF preflight. Session
cookies are sent by the API client; CSRF tokens stay in memory.

## Implemented pages and API operations

| Page / feature | Existing API operations | Backend permission boundary |
|---|---|---|
| Dashboard | `GET /api/v1/support-requests?limit=5` | `support-requests:read:own` or `support-requests:read:organization` |
| Support list/create | `GET /api/v1/support-requests` with `limit`, `cursor`, optional `status`; `POST /api/v1/support-requests` with `Idempotency-Key` and `{title, description}` | `support-requests:read:own` / `support-requests:read:organization`; `support-requests:create` |
| Request details/messages | `GET /api/v1/support-requests/{requestId}`; `GET .../{requestId}/messages` with `limit`, `cursor`, optional `messageKind`; `POST .../{requestId}/messages` with `Idempotency-Key` and `{messageKind, body}` | Request ownership/organization visibility plus `support-requests:messages:read` and `support-requests:messages:create`; internal notes remain server-filtered |
| Request workflow | `PATCH /api/v1/support-requests/{requestId}` with `{outcomeStatus, reason?}`; `PATCH .../{requestId}/assignment` with `{assignedToMembershipId}`; `POST .../{requestId}/close` | `support-requests:update`, `support-requests:assign`, and `support-requests:close`; lifecycle transitions are validated by Java |
| AI analysis | `POST /api/v1/support-requests/{requestId}/analysis` with `{includeTroubleshooting}` and `Idempotency-Key`; `GET .../{requestId}/agent-runs/{agentRunId}` returns status; `GET .../{requestId}/analysis-results?limit=&cursor=` returns persisted results and currently visible citations | `support-requests:analysis:create`, applicable request-read permission, and `knowledge:retrieve`; result history requires request visibility |
| Knowledge | `/api/v1/knowledge/documents` list/create; document GET/PUT; `POST .../{documentId}/ingestion`; GET status/chunks; `POST .../{documentId}/archive`; `POST /api/v1/knowledge/retrieval` with `{query, limit}` | `knowledge:documents:read`, `knowledge:documents:manage`, `knowledge:access:manage`, or `knowledge:retrieve`, enforced by Java |
| Knowledge grants | `POST .../{documentId}/user-grants` or `/role-grants` with `{targetId}`; `GET` each collection with `limit`/`cursor`; `DELETE` the corresponding `.../{grantId}` route | `knowledge:access:manage`; target membership/role must belong to the active organization and be active |
| Approvals | `GET /api/v1/approvals?status=&limit=`; `GET /api/v1/approvals/{approvalId}`; `POST .../{approvalId}/approve` or `/reject` with the matching `{decision}`; request-bound creation via `POST /api/v1/support-requests/{requestId}/approvals` and `Idempotency-Key` | `approvals:read`, `approvals:review`, or `approvals:create`; backend prohibits self-review and validates expiry/provenance |
| Simulated tools | `GET /api/v1/tools`; `POST /api/v1/tool-executions` with `{approvalId}` and `Idempotency-Key`; `GET /api/v1/tool-executions/{executionId}`; `GET /api/v1/tool-executions?limit=&cursor=` for persisted history | Catalogue uses `approvals:create`; execution requires `tools:execute`; execution lookup/history requires `approvals:read`, with history additionally restricted to organization-wide support readers |

The client uses only implemented fields and supported status values. Support
request list filters are limited to status; it does not add search, priority,
sorting, or offset pagination. Support, knowledge, membership directory,
analysis history, grant history, and execution history follow the backend's
cursor/limit contract; approvals use the implemented status/limit list (no
cursor).

## Permission-aware presentation

The API exposes effective permission codes and a limited active-member
directory, but no role directory or role/grant administration API. The
frontend uses permission codes for presentation and handles actual `401`/`403`
responses; every read/write continues to be authorized by Spring Security and
service-level tenant RBAC. Requester comparison is used only to choose a
convenient message form; the backend still enforces author kind and visibility.
The backend exposes tenant-scoped audit reads to callers with `audit:read`;
the frontend currently has no audit-events page or audit-query controls.

Knowledge document results and chunks are displayed only when returned by the
permission-filtered Java endpoints. Retrieval responses and AI citations are
rendered as plain text with their actual document/chunk identifiers. The UI
does not independently decide whether AI output is safe or authorized.

## Known API and product limitations

- `GET /api/v1/permissions` exposes effective permission codes for UI
  presentation; it is not an authorization boundary and the backend remains
  default-deny. There is no role directory or role/grant administration API.
- The member directory is deliberately limited to active membership IDs and
  is available only to callers with organization-wide support read and
  assignment permissions. It omits contact details and identity-provider data.
- Analysis history is persisted. Historical citation metadata is returned
  only for sources linked to the persisted response and visible to the caller
  at read time; it does not provide a new analysis or an unfiltered document
  view.
- Grant history is available only to callers with `knowledge:access:manage`.
  The model has active/revoked states and no grant-expiry field.
- Tool execution history returns safe simulation summaries and provenance,
  not raw inputs or internal exception details; organization-wide history
  requires both `approvals:read` and organization-wide support read.
- Support priority and title search are not part of the current request DTO or
  list contract. There is no dedicated reporting/metrics API.
- Tool policy administration is not included in the UI. Tools appear only
  when the backend returns them as enabled for the active organization. No
  production action is offered.
- OIDC and AI analysis are disabled by default in backend configuration and
  require operator configuration. The frontend cannot create memberships,
  role grants, organization policies, or permissions.

Optional deployment packaging and the additional tenant-scoped API read
endpoints are documented separately. All proposed migrations V1–V6 remain
unapplied; no migration is needed for these API additions. The frontend and
deployment configuration have not been built or runtime-verified.
