# API Contracts: Autonomous Enterprise AI System

## 1. Document Control

| Field | Value |
|---|---|
| Document | API Contracts |
| Project | Autonomous Enterprise AI System |
| Version | 1.1 |
| Status | Draft |
| Date | 2026-12-02 |
| Authority | Approved PRD, SRS, Use Cases, Threat Model, System Architecture, Sequence Diagrams, and Database ER Diagram |

This document combines the approved logical contract with a partial implementation record. Sections may describe planned behavior; the implementation inventory in Section 32 is the source of truth for the Milestone 11 endpoints verified against the current Spring controllers and DTOs. It does not imply that migrations have been applied or that the system has been runtime-verified.

## 2. API Design Objectives

- Give the React + TypeScript frontend one authoritative public business API: Java 25 / Spring Boot.
- Keep Python FastAPI and LangGraph behind a private, bounded service-to-service contract.
- Make request, error, status, authorization, approval, and audit semantics consistent and testable.
- Bind all protected operations to trusted server-resolved identity, organization, and membership context.
- Distinguish model recommendations from backend policy decisions, human decisions, and confirmed simulated results.
- Support the approved MVP with internal `SupportRequest` records and allow-listed simulated actions only.
- Browser authentication is implemented as optional provider-agnostic OIDC with a server-side session; provider deployment, LLM provider, and production service topology remain open.

## 3. API Architecture and Responsibilities

| Boundary | Responsibility | Must not do |
|---|---|---|
| React + Axios -> Spring Boot | All browser-facing operations: authentication entry point, identities/memberships, support requests/messages, analysis requests/status, knowledge reads, approvals, simulations, audit review, and bounded reporting. | Call FastAPI, LangGraph, MariaDB, a retrieval component, or tool adapters directly. |
| Spring Boot API | Authoritative identity context, tenant scope, deterministic authorization, request state, validation, policy evaluation, approvals, simulated execution, persistence, and audit decisions. | Treat AI output as authorization or report unconfirmed success. |
| Spring Boot -> FastAPI | Internal, bounded AI request with minimum necessary trusted context, eligible knowledge, correlation, and deadline. Validate all response data. | Delegate business state or execution authorization. |
| FastAPI -> LangGraph | Run only configured request-scoped workflow steps. | Grant access, approve actions, or call tools. |
| LangGraph -> model provider | Provider-isolated generation using task-relevant, permission-eligible data. An optional OpenAI adapter is available but disabled by default. | Send secrets or unauthorized knowledge; use model output as policy. |
| Spring Boot -> MariaDB / retrieval component | Persist organization-scoped relational entities and metadata; apply permission-filtered relational phrase retrieval and coordinate referentially consistent workflow state. Long-term semantic/vector retrieval remains undecided. | Trust an identifier, relevance score, or client organization claim as authorization. |

“Policy service”, approval module, audit module, knowledge access, and tool catalog are logical Spring Boot modules, not new microservices.
Only Spring Boot may invoke a tool adapter. FastAPI and LangGraph have no tool-execution endpoint or direct execution path.

## 4. API Standards and Conventions

- Proposed public API is JSON over HTTPS in a deployed environment; exact local transport is deployment-specific.
- UTF-8 JSON uses `camelCase`; timestamps are RFC 3339 UTC strings.
- IDs are opaque UUID strings. Possession of an ID grants no access.
- Public resource names use plural nouns. `/api/v1/support-requests` is the canonical public route naming convention for the tenant-owned `SupportRequest` resource.
- Public operations use `/api/v1`; internal AI processing uses a separately protected `/internal/v1` namespace.
- Responses and errors use the common envelopes in Sections 9–10. `204 No Content` is used only when no representation is returned.
- Unknown fields are rejected on security-sensitive request bodies unless a specific contract explicitly allows an extension field.
- All organization, membership, role, document, proposal, and audit filters are derived or checked server-side.
- `Location` may identify a newly created resource; it is not proof of authorization.
- A request body MUST NOT include an authoritative `organizationId`, acting `identityPrincipalId`, acting `membershipId`, role, approval state, or policy outcome.
- `IdentityPrincipal` is the global identity. `ExternalIdentity` is the verified provider issuer/subject pair linked to that principal. `OrganizationMembership` is the organization-scoped actor and must be used for tenant-owned operations.

## 5. Base URLs and Versioning

The following are proposed logical bases, not selected deployment hostnames:

| Audience | Base path | Exposure |
|---|---|---|
| React client | `/api/v1` | Public business API served by Spring Boot. |
| FastAPI AI service | `/internal/v1` | Internal service path protected by a configured bearer token and called only by the Spring Boot client. Optional TLS and private-network container packaging exist; production network policy, certificate issuance/rotation, and token rotation remain operator responsibilities. Never expose through the browser API gateway. |

Version in the path is the public contract major version. Additive optional response fields may be introduced compatibly; removing/renaming fields or changing semantics requires a version decision. The exact hostname, TLS termination, gateway, and internal network boundary are unresolved.

## 6. Authentication Contract

The backend implements optional provider-agnostic OIDC authorization-code login through Spring Security OAuth2 Client. OIDC is disabled until configured with an issuer, client ID, and client secret. Authentication uses a server-side HTTP session; the browser receives an HttpOnly session cookie, not an API access-token response. See [Authentication and Identity Architecture](../architecture/AUTHENTICATION_AND_IDENTITY.md) for configuration and implementation boundaries.

- Login starts at `/oauth2/authorization/enterprise-oidc` and returns through `/login/oauth2/code/enterprise-oidc`. The configured provider must support standard OIDC discovery and registered redirect URI.
- Spring Security validates the OIDC response. The application resolves the exact issuer and case-sensitive `sub` against `ExternalIdentity`; email is never an identity key.
- A first login may provision a global `IdentityPrincipal` and its `ExternalIdentity` transactionally. A disabled principal or unlinked identity is rejected. Login does not create an organization membership, assign roles, or choose an organization.
- `GET /api/v1/auth/session` reports the authenticated global `identityPrincipalId` only. Authentication is not tenant authorization. `GET /api/v1/auth/organization-context/options` lists eligible memberships; `PUT /api/v1/auth/organization-context` selects by membership ID only after server-side ownership and lifecycle checks. The selected membership is stored in the server-side session and revalidated when used. No client-supplied organization ID, header, claim, or membership ID is accepted as authorization by itself.
- Organization access requires an `ACTIVE` identity principal, `ACTIVE` organization, and `ACTIVE` membership. Tenant business operations must use a server-resolved context and an explicit active role/permission grant scoped to that organization. `TenantAuthorizationService` provides the reusable default-deny permission check; support-request and message endpoints apply it together with resource ownership and tenant predicates.
- `OrganizationContextFilter` rejects requests to non-authentication API routes unless the current session contains an eligible selected membership. It places only the revalidated server-side context on the request; handlers still need resource-level permission checks.
- Browser clients obtain a CSRF token from `GET /api/v1/auth/csrf` and submit it for state-changing requests, including logout. Spring Security's CSRF protection is enabled.
- Session fixation protection is enabled. Cookie defaults are HttpOnly, Secure, and SameSite=Lax, with a 30-minute session timeout. The Secure flag may be disabled only for local HTTP development.
- Authentication and authorization errors expose generic 401/403 responses without provider details, tokens, or account-existence information. Provider or identity-store outages return a generic 503. Credentials and tokens must not be logged.

## 7. Authorization and RBAC

The implementation evaluates documented permission-catalog codes through active, tenant-scoped role and grant records. Support API operation keys are defined below, but no role names, permission-catalog rows, or grants are seeded. Role-to-permission mappings and role/grant administration remain policy decisions.

| Capability | Intended actor | Server-side rule |
|---|---|---|
| Own support request create/read/message/escalation | Employee | Explicit `support-requests:create`, `support-requests:read:own`, `support-requests:update`, `support-requests:messages:read`, and `support-requests:messages:create` keys plus server-verified ownership. |
| Organization-scoped request read/update/assignment/close | IT support analyst | Explicit organization read and operation keys; every resource lookup remains organization-scoped. |
| Proposal review/decision | Authorized approver | Explicit reviewer authorization for the proposal's organization and action. |
| Knowledge curation | Organization administrator | Only when optional admin configuration is enabled; organization-scoped. |
| Audit read | Governance/audit reviewer | Explicit audit-read permission; administrator status alone is insufficient. |
| Metrics read | Authorized analyst/reviewer | Role- and organization-scoped; aggregate/minimized output. |

Spring Boot evaluates authorization for every protected read/write and again before simulated execution. AI, model, UI, role labels, request IDs, and approval records are not authority by themselves. A recorded approval does not bypass current deterministic policy.

## 8. Common Request Headers

| Header | Direction | Required | Meaning |
|---|---|---:|---|
| `Content-Type: application/json` | Request with body | Yes | JSON request representation. |
| `Accept: application/json` | Public request | Recommended | Preferred response format. |
| `JSESSIONID` session cookie | Browser request | Protected paths | HttpOnly, Secure, SameSite=Lax by default; session is server-side. Never use an AI/service credential in the browser. |
| `Idempotency-Key` | Support request and message creation | Yes | 1–128 characters from `[A-Za-z0-9._:-]`; hashed at rest and scoped to organization and authenticated membership. |
| `X-CSRF-TOKEN` | State-changing browser request | Required when CSRF protection applies | Obtain the current token from `GET /api/v1/auth/csrf`; do not disable CSRF for browser sessions. |
| `X-Correlation-ID` | Request/response | Optional inbound; always returned/generated | Opaque correlation value. The frontend creates one per API operation, reuses it for its CSRF preflight, and propagates it to Spring Boot; the server validates or replaces invalid input. Not an authorization credential. |
| `Idempotency-Key` | Selected POST requests | Required on create/action requests as noted | Client-generated opaque key scoped to authenticated actor, organization, route, and request-body fingerprint. Exact retention window is unresolved. |
| `If-Match` | Conditional update where enabled | Optional contract decision | If implemented, must be tied to current representation/version; unsupported preconditions return `428` or documented conflict. No ETag/version field is assumed by this document. |

The server must not echo credentials, authorization headers, or sensitive client-provided correlation data in response bodies or logs.

## 9. Common Response Structure

Public JSON success responses use:

```json
{
  "data": {},
  "meta": {
    "correlationId": "c0a80123-4567-489a-9abc-123456789abc"
  }
}
```

Collections additionally return:

```json
{
  "data": [],
  "meta": {
    "correlationId": "c0a80123-4567-489a-9abc-123456789abc",
    "page": {
      "limit": 20,
      "nextCursor": null
    }
  }
}
```

For `202 Accepted`, `data` contains the accepted resource/run reference and its current state; it does not mean AI processing or an action completed. Resource status is the backend's persisted state, not an AI narrative.

## 10. Error Response Standards

Errors use the stable flat envelope implemented by `ApiErrorResponse`:

```json
{
  "timestamp": "2026-11-13T07:55:00Z",
  "status": 400,
  "errorCode": "VALIDATION_FAILED",
  "message": "Request validation failed.",
  "path": "/api/v1/support-requests",
  "correlationId": "c0a80123-4567-489a-9abc-123456789abc",
  "fieldErrors": [
    {
      "field": "description",
      "message": "must not be blank"
    }
  ]
}
```

This is the existing implementation contract and the source of truth. The previous nested `error`/`details` shape is not used. The implementation exposes `timestamp`, `status`, `errorCode`, `message`, `path`, `correlationId`, and `fieldErrors[]`; no second or aliased envelope will be added.

Do not disclose stack traces, SQL, prompts, secrets, internal hostnames, unauthorized resource existence, or provider credentials. Expected status mapping:

| HTTP | Use |
|---:|---|
| 400 | Malformed JSON, invalid query/path syntax, unsupported fields, or validation errors. Return `VALIDATION_FAILED` or another existing 400-specific error code. |
| 401 | Missing or invalid OIDC/session authentication. Return `UNAUTHENTICATED`. No principal or organization data is inferred in this state. |
| 403 | Authenticated caller lacks the required platform or organization capability. Return `ACCESS_DENIED`; use a concealed 404 only where policy requires hiding resource existence. |
| 404 | Resource not found or intentionally concealed by authorization policy. Return `RESOURCE_NOT_FOUND`. |
| 409 | State conflict, uniqueness conflict, duplicate/idempotency conflict, invalid lifecycle transition, stale proposal, or already-decided approval. Return `CONFLICT` when implemented. |
| 413 | Request exceeds documented size limit. |
| 415 | Unsupported media type. |
| 422 | Semantically invalid request when the implementation distinguishes it from 400; use consistently. |
| 429 | Rate limit exceeded; return `Retry-After` if meaningful. |
| 500 | Unexpected internal failure with safe message. Return `INTERNAL_SERVER_ERROR` and never disclose stack traces or persistence/provider details. |
| 503 | Required service unavailable or deadline expired before successful processing; truthful state only. |
| 504 | Upstream AI/internal processing deadline exceeded; no success or execution implied. |

Validation errors do not retry. Authorization/policy denials are not retryable. If a support request was persisted before AI failure, return its current persisted state rather than a success-shaped answer.

## 11. Authentication API Contracts

### GET `/oauth2/authorization/enterprise-oidc`

Starts the configured OIDC authorization-code login in the browser. This endpoint exists only when `OIDC_ENABLED=true`; it redirects to the configured issuer and accepts no client-supplied identity or organization.

### GET `/login/oauth2/code/enterprise-oidc`

OIDC provider callback handled by Spring Security. The callback validates the OIDC response, resolves or provisions the exact external identity, and establishes the server-side session. Authentication failures redirect to the generic `/api/v1/auth/login-failed` response; provider or identity-store outages return a generic `503 AUTHENTICATION_UNAVAILABLE`.

### GET `/api/v1/auth/csrf`

Returns the current CSRF header name, parameter name, and token for browser requests. The response is non-cacheable; the token is not an authentication credential.

### GET `/api/v1/auth/session`

| Contract field | Definition |
|---|---|
| Purpose | Confirm the current authenticated global identity. |
| Authentication | Required server-side session. |
| Success | `200 OK` with `identityPrincipalId` only. |
| Errors | `401` if unauthenticated; `403` if denied. |
| Validation | Does not select or report an organization, membership, role, or capability. |

### GET `/api/v1/auth/organization-context/options`

Returns the caller's active memberships in active organizations, with membership ID, organization ID, and display name. It does not expose memberships belonging to another principal or memberships that are not eligible for access.

| Contract field | Definition |
|---|---|
| Authentication | Required server-side session. |
| Success | `200 OK`, possibly an empty list. |
| Errors | `401` unauthenticated; `403` if the global principal is disabled; `500` on an unexpected failure. |
| Validation | Memberships are looked up by the authenticated global principal; the client cannot supply an organization filter. |

### GET `/api/v1/auth/organization-context`

Returns the selected organization and membership from the current server-side session after revalidating principal, membership, and organization lifecycle.

| Contract field | Definition |
|---|---|
| Authentication | Required server-side session. |
| Success | `200 OK` with `organizationId`, `membershipId`, and `organizationName`. |
| Errors | `401`, `403` if context is no longer eligible, `409 ORGANIZATION_CONTEXT_REQUIRED` if none is selected, `500` on an unexpected failure. |
| Validation | Uses the stored membership ID and authenticated principal; an organization ID from the request is not used. Invalid stale context is cleared. |

### PUT `/api/v1/auth/organization-context`

Selects one of the authenticated principal's own eligible memberships and stores that membership ID in the server-side session. The membership ID is an untrusted selector, not authority; the server verifies ownership and active lifecycle before storing it. A CSRF token is required.

```json
{"membershipId":"bbbbbbbb-bbbb-4bbb-8bbb-bbbbbbbbbbbb"}
```

| Contract field | Definition |
|---|---|
| Authentication | Required server-side session. |
| Success | `200 OK` with the selected organization and membership context. |
| Errors | `400` malformed request; `401`; `403 ORGANIZATION_ACCESS_DENIED` for an ineligible membership; `404 RESOURCE_NOT_FOUND` if the membership is not owned by the caller; `500` on an unexpected failure. |
| Validation | Accepts no organization ID, ignores no caller-supplied role, and requires a valid CSRF token. |

### DELETE `/api/v1/auth/organization-context`

Clears the current session's selected organization membership. Requires a valid CSRF token; does not invalidate the authenticated session.

| Contract field | Definition |
|---|---|
| Authentication | Required server-side session. |
| Success | `204 No Content`. |
| Errors | `401`, `403` if CSRF validation fails. |
| Validation | Only the caller's selected session context is cleared. |

### GET `/api/v1/auth/login-failed`

Returns a generic `401 AUTHENTICATION_FAILED` response without exposing provider errors or account state.

### POST `/api/v1/auth/logout`

| Contract field | Definition |
|---|---|
| Purpose | End the current authenticated server-side session. |
| Authentication | Required current session. |
| Required permission | Authenticated principal. |
| Path/query | None. |
| Request body | Empty; no JSON body. |
| Success | `204 No Content`. |
| Errors | `401`, `403`; no protected details. A valid CSRF token is required. |
| Validation | Only the current caller session is targeted; no principal/session ID may select another principal's session. |
| Traceability | SRS-AUTH-001, SRS-AUTH-004; UC-001. |

### GET `/api/v1/identity/me`

This is a future profile contract and is not implemented by the authentication foundation. The current implemented endpoint is `GET /api/v1/auth/session`, which returns only the global principal ID and does not select an organization.

| Contract field | Definition |
|---|---|
| Purpose | Return the authenticated principal's allowed organization-scoped profile and capabilities. |
| Authentication | Required. |
| Required permission | Authenticated principal. |
| Path/query/body | None. |
| Success | `200 OK`; only server-resolved `identityPrincipalId`, `organizationId`, `membershipId`, and non-secret `Role`/capability data. |
| Errors | `401`, `403`, `500`. |
| Validation | Never return authentication proof, signing material, provider/service credentials, or another principal's data. The identity principal may hold memberships in multiple organizations; this response shows only a server-validated selected organization and membership context. |
| Traceability | SRS-AUTH-002, SRS-AUTH-005, SRS-AUTHZ-002; UC-001. |

```json
{
  "data": {
    "identityPrincipalId": "11111111-1111-4111-8111-111111111111",
    "organizationId": "aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa",
    "membershipId": "bbbbbbbb-bbbb-4bbb-8bbb-bbbbbbbbbbbb",
    "displayName": "Demo Employee",
    "roles": ["employee"],
    "capabilities": ["support-requests:create", "support-requests:read:own"]
  },
  "meta": {
    "correlationId": "c0a80123-4567-489a-9abc-123456789abc"
  }
}
```

The example represents one server-resolved current organization and membership context. An `IdentityPrincipal` may have memberships in multiple organizations. Context selection uses the authenticated principal's verified membership ID, which is checked server-side and stored in the session; a client-controlled organization ID is never authority.

## 12. Identity and Organization Membership API Contracts

### GET `/api/v1/organization-memberships`

| Contract field | Definition |
|---|---|
| Purpose | List organization actors visible to an authorized organization-scoped reviewer or analyst. |
| Authentication | Required. |
| Required permission | Explicit organization-scoped membership-directory read; exact role mapping is policy configuration. |
| Path parameters | None. |
| Query parameters | `limit`, `cursor`, optional `status`; see Section 23. |
| Request body | None. |
| Success | `200 OK`, paginated minimal membership profiles. |
| Errors | `400`, `401`, `403`, `429`, `500`. |
| Validation | Organization context is derived from the trusted server context; email and unnecessary principal/external identity fields are omitted. |
| Traceability | SRS-AUTH-005, SRS-AUTHZ-002–003, SRS-TEN-001–002; UC-001, UC-012. |

### GET `/api/v1/organization-memberships/{membershipId}`

| Contract field | Definition |
|---|---|
| Purpose | Read an organization membership within the caller's permitted organization and membership scope. |
| Authentication | Required. |
| Required permission | Own membership or explicit organization-scoped membership-directory read. |
| Path parameters | `membershipId`: organization-scoped membership UUID. |
| Query parameters/body | None. |
| Success | `200 OK`, minimal membership representation. |
| Errors | `400`, `401`, `403` or concealed `404`, `500`. |
| Validation | Validate UUID syntax and tenant scope; use the membership's organization plus membership key for authorization and disclosure. |
| Traceability | SRS-AUTH-002, SRS-AUTHZ-002–003, SRS-TEN-002, SRS-API-002; UC-001. |

## 13. Support Request API Contracts

All support request endpoints operate on the canonical `SupportRequest` entity. No live service-desk API is called.

### POST `/api/v1/support-requests`

| Contract field | Definition |
|---|---|
| Purpose | Create an organization-scoped internal support request. |
| Authentication | Required. |
| Required permission | `support-requests:create`. |
| Path/query | None. |
| Request headers | Required `Idempotency-Key` (1–128 characters from `[A-Za-z0-9._:-]`); raw key is never persisted. |
| Request body | Required `title`, `description`; do not accept authoritative requester membership, organization, status, external request ID, role, or approval state. |
| Success | `201 Created`, `Location` to resource; the request is persisted in `open` status. Analysis is not started by this endpoint in this milestone. |
| Errors | `400`, `401`, `403`, `409` idempotency conflict, `429`, `500`, `503`. |
| Validation | Nonblank title up to 255 characters and description up to 12,000 characters; reject unknown fields; treat text as untrusted. Requester membership and organization are server-derived. |
| Traceability | SRS-FR-001–002, SRS-TKT-001, SRS-TEN-001–002, SRS-API-001–002; UC-002. |

```json
{
  "title": "VPN connection issue",
  "description": "The VPN client disconnects shortly after connecting."
}
```

```json
{
  "data": {
    "requestId": "22222222-2222-4222-8222-222222222222",
    "title": "VPN connection issue",
    "description": "The VPN client disconnects shortly after connecting.",
    "status": "open",
    "createdAt": "2026-11-13T07:55:00Z",
    "updatedAt": "2026-11-13T07:55:00Z"
  },
  "meta": {
    "correlationId": "c0a80123-4567-489a-9abc-123456789abc"
  }
}
```

The initial `open` state is an internal processing state, not a terminal SRS outcome. AI analysis remains a separate synchronous operation at `POST /api/v1/support-requests/{requestId}/analysis`; request creation does not invoke it automatically.

### GET `/api/v1/support-requests`

| Contract field | Definition |
|---|---|
| Purpose | List support requests accessible to the caller. |
| Authentication | Required. |
| Required permission | `support-requests:read:own` for requester-owned records or `support-requests:read:organization` for organization-wide reads. |
| Path/query | Query: `limit` (default 20, range 1–100), `cursor`, optional allow-listed `status`; fixed newest-first order. No client authority via `organizationId`, `identityPrincipalId`, or `membershipId`. |
| Request body | None. |
| Success | `200 OK`, paginated support request summaries. |
| Errors | `400`, `401`, `403`, `429`, `500`, `503`. |
| Validation | Allowed statuses only; all filters combine with the server-resolved tenant and record scope. Results order by `created_at DESC, request_id DESC`. |
| Traceability | SRS-FR-002, SRS-FR-018, SRS-TEN-002, SRS-TKT-002, SRS-API-002; UC-003, UC-011. |

### GET `/api/v1/support-requests/{requestId}`

| Contract field | Definition |
|---|---|
| Purpose | Retrieve an authorized support request. Response/source metadata is not part of this milestone. |
| Authentication | Required. |
| Required permission | `support-requests:read:own` for the requester or `support-requests:read:organization` for an organization-scoped reader. |
| Path parameters | `requestId`: tenant-owned support request UUID. |
| Query/body | None. |
| Success | `200 OK`, support request representation. |
| Errors | `400`, `401`, `403` or concealed `404`, `500`, `503`. |
| Validation | Query by both server-resolved organization and request ID; conceal non-owned records when organization-wide read is absent. |
| Traceability | SRS-FR-002–005, SRS-TEN-002, SRS-TKT-002, SRS-API-002; UC-003. |

### PATCH `/api/v1/support-requests/{requestId}`

| Contract field | Definition |
|---|---|
| Purpose | Apply a constrained workflow transition; arbitrary field patching is not supported. |
| Authentication | Required. |
| Required permission | `support-requests:update` and an applicable own-request or organization-wide read scope; escalation also requires `support-requests:messages:create`. |
| Path parameters | `requestId`: tenant-owned support request UUID. |
| Query | None. |
| Request body | `outcomeStatus` and optional `reason`. An owner may request `escalated` with a required reason (persisted as a clarification message). An organization-scoped reader may set `in_progress` or set `answered` only after a response message exists. |
| Success | `200 OK`, persisted support request representation. |
| Errors | `400`, `401`, `403` or concealed `404`, `409` invalid/stale transition, `500`, `503`. |
| Validation | Enforce the transition matrix in the canonical database model. Reject user attempts to set `awaiting_approval`, `rejected`, or `failed`; those outcomes require later workflow/system integration. Optimistic row versioning rejects stale concurrent writes. |
| Traceability | SRS-FR-013, SRS-FR-018, SRS-AUTHZ-008, SRS-TKT-002–004, SRS-TKT-007, SRS-DB-006, SRS-ERR-009; UC-011. |

```json
{
  "outcomeStatus": "escalated",
  "reason": "The suggested steps did not resolve the issue."
}
```

```json
{
  "data": {
    "requestId": "22222222-2222-4222-8222-222222222222",
    "status": "escalated",
    "updatedAt": "2026-11-13T08:03:00Z"
  },
  "meta": {
    "correlationId": "c0a80123-4567-489a-9abc-123456789abc"
  }
}
```

### PATCH `/api/v1/support-requests/{requestId}/assignment`

| Contract field | Definition |
|---|---|
| Purpose | Assign or unassign a request to one active membership in the same organization; this is not an external ticket queue. |
| Authentication | Required. |
| Required permission | `support-requests:assign` and `support-requests:read:organization`. |
| Request body | Required `assignedToMembershipId`; UUID assigns to that active same-organization membership; explicit `null` unassigns. |
| Success | `200 OK`, persisted support request representation. |
| Errors | `400`, `401`, `403` or concealed `404`, `409`, `500`. |
| Validation | The acting membership is server-derived. Reject cross-organization, pending, suspended, revoked, or disabled assignees. |

### POST `/api/v1/support-requests/{requestId}/close`

| Contract field | Definition |
|---|---|
| Purpose | Close a request without deleting its record or messages. |
| Authentication | Required. |
| Required permission | `support-requests:close` and applicable own-request or organization-wide read scope. |
| Success | `200 OK`, persisted support request representation with `closed` status. |
| Errors | `401`, `403` or concealed `404`, `409` invalid transition, `500`. |
| Validation | Closed requests are terminal; repeated or stale transitions return `409`. |

## 14. Request Message API Contracts

### GET `/api/v1/support-requests/{requestId}/messages`

| Contract field | Definition |
|---|---|
| Purpose | List permitted `RequestMessage` rows for an accessible support request. |
| Authentication | Required. |
| Required permission | `support-requests:messages:read` plus own-request or organization-wide request-read permission. |
| Path parameters | `requestId`: tenant-owned support request UUID. |
| Query | `limit` (default 20, range 1–100), `cursor`, optional `messageKind` (`clarification`, `response`, `internal_note`). |
| Body | None. |
| Success | `200 OK`, paginated request message entries. |
| Errors | `400`, `401`, `403` or concealed `404`, `429`, `500`. |
| Validation | Tenant/resource check precedes message retrieval. Results order by `created_at DESC, message_id DESC`. Internal notes are returned only to organization-scoped readers. `authorMembershipId` is present for membership authors and null for system/AI; API callers cannot choose author kind. |
| Traceability | SRS-TKT-002–004, SRS-TEN-002, SRS-AUTHZ-003; UC-003, UC-011. |

### POST `/api/v1/support-requests/{requestId}/messages`

| Contract field | Definition |
|---|---|
| Purpose | Add an employee clarification or authorized analyst note to an internal support request. |
| Authentication | Required. |
| Required permission | `support-requests:messages:create` plus applicable own-request or organization-wide request-read permission. |
| Path parameters | `requestId`: tenant-owned support request UUID. |
| Query | None. |
| Request headers | Required `Idempotency-Key` (1–128 characters from `[A-Za-z0-9._:-]`). Raw key is never persisted. |
| Request body | `body`, `messageKind`; author membership and organization are server-derived. Requester-owned messages must be `clarification`; organization-scoped authors may create `response` or `internal_note`. |
| Success | `201 Created`, persisted request message representation. |
| Errors | `400`, `401`, `403` or concealed `404`, `409`, `413`, `429`, `500`, `503`. |
| Validation | Nonblank body up to 12,000 characters; allowed kinds only; reject unknown body fields including author, organization, status, and external identity fields. Content is untrusted. Idempotency keys are hashed and bound to an actor-scoped request fingerprint; replay with a different body returns `409`. |
| Traceability | SRS-AI-007, SRS-TKT-001, SRS-TKT-003–004, SRS-TEN-001–002, SRS-API-002; UC-002, UC-011. |

```json
{
  "messageKind": "clarification",
  "body": "The issue occurs on the office Wi-Fi network."
}
```

```json
{
  "messageKind": "response",
  "body": "The issue is resolved after reconnecting the access point."
}
```

```json
{
  "data": {
    "messageId": "33333333-3333-4333-8333-333333333333",
    "requestId": "22222222-2222-4222-8222-222222222222",
    "authorMembershipId": "bbbbbbbb-bbbb-4bbb-8bbb-bbbbbbbbbbbb",
    "authorKind": "membership",
    "messageKind": "response",
    "body": "The issue is resolved after reconnecting the access point.",
    "createdAt": "2026-11-13T08:04:00Z"
  },
  "meta": {
    "correlationId": "c0a80123-4567-489a-9abc-123456789abc"
  }
}
```

## 15. AI Support Request Analysis API Contracts

### POST `/api/v1/support-requests/{requestId}/analysis`

| Contract field | Definition |
|---|---|
| Purpose | Synchronously run the bounded IT Support Agent through Spring Boot and its private FastAPI client, durably record the run, AI message, result, citations, and authoritative request outcome. FastAPI is never exposed to the browser. |
| Authentication | Required. |
| Required permission | `support-requests:analysis:create`, applicable own-request or organization-wide request-read permission, and `knowledge:retrieve` for filtered retrieval. |
| Path parameters | `requestId`: tenant-owned support request UUID. |
| Query | None. |
| Request body | Optional `includeTroubleshooting` boolean (defaults to false). Question text is taken from the authorized support request. Reject unknown fields; no client prompt, provider, organization, membership, tool, or authorization override. |
| Required header | `Idempotency-Key`: 1–128 ASCII characters from `[A-Za-z0-9._:-]`. Only its SHA-256 hash and a request fingerprint are persisted. |
| Success | `200 OK` with persisted `requestId`, `agentRunId`, `status`, exact `configVersion`, structured `result`, `resultMessageId`, run timestamps, and correlation ID. An identical completed replay returns the persisted result after reauthorizing its citations. |
| Errors | `400` malformed input or disabled troubleshooting option, `401` unauthenticated, `403` missing permission, concealed `404` inaccessible request, `409` key/payload conflict, in-progress run, invalid request state, or exhausted attempts, `502` invalid AI response/citation, `503` service/provider/config unavailable, `504` deadline exceeded. |
| Validation | Revalidate active tenant context and request access; only `OPEN`, `IN_PROGRESS`, or retryable `FAILED` requests may start. Pin the latest enabled tenant configuration, retrieve using the same server-resolved membership, send no more than 20 eligible chunks, and validate correlation, request/run IDs, response bounds, recommendation/reason consistency, and exact citation metadata against both retrieved and currently visible chunks before committing. |
| Lifecycle | Create the run as `PENDING` and transition it to `RUNNING` in the start transaction; commit `RUNNING` and minimized lifecycle/audit events before calling FastAPI. Persist the AI response message, structured result, `MessageSource` rows, request status, final run status, and audit event in one transaction. At most two attempts use the original idempotency key; a `RUNNING` attempt older than 30 seconds can be recovered only by a matching retry. |
| Traceability | SRS-FR-006, SRS-FR-019–020, SRS-AI-001–009, SRS-API-004–005, SRS-API-009, SRS-ERR-004–006; UC-004–007. |

```json
{
  "includeTroubleshooting": true
}
```

```json
{
  "data": {
    "requestId": "22222222-2222-4222-8222-222222222222",
    "agentRunId": "44444444-4444-4444-8444-444444444444",
    "status": "completed",
    "configVersion": 3,
    "result": {
      "recommendation": "answer",
      "decisionReason": "supported_information",
      "answer": "Use the password reset portal.",
      "suggestions": [],
      "sources": [
        {
          "documentId": "99999999-9999-4999-8999-999999999999",
          "chunkId": "88888888-8888-4888-8888-888888888888",
          "documentKey": "password-help",
          "revision": 1,
          "title": "Password help",
          "sourceReference": null,
          "chunkNumber": 1
        }
      ]
    },
    "resultMessageId": "33333333-3333-4333-8333-333333333333",
    "startedAt": "2026-12-02T07:25:00Z",
    "completedAt": "2026-12-02T07:25:02Z"
  },
  "meta": {
    "correlationId": "c0a80123-4567-489a-9abc-123456789abc"
  }
}
```

`decisionReason` is one of `supported_information`, `insufficient_evidence`, `sensitive_request`, `conflicting_evidence`, `uncertain`, `clarification_required`, or `human_review_required`. Only `supported_information` may accompany `answer`; only `clarification_required` may accompany `clarify`; the other reasons require `escalate`. `answer` results require at least one source. AI messages use `authorKind=ai`; citations are represented by normalized `MessageSource` rows. The run link to its result message is persisted.

### GET `/api/v1/support-requests/{requestId}/agent-runs/{agentRunId}`

| Contract field | Definition |
|---|---|
| Purpose | Read the current persisted status and minimized lifecycle metadata for one run. |
| Authentication | Required. |
| Required permission | Access to the parent support request using own-request or organization-wide read permission. |
| Success | `200 OK` with `requestId`, `agentRunId`, `status`, pinned `configVersion`, bounded `attemptCount`, and timestamps. It does not return answer text or citations. |
| Errors | `401`, `403` or concealed `404`, `500`, `503`. |
| Validation | Query by server-resolved organization, request ID, and run ID. Run IDs do not grant access. |

### POST `/api/v1/agent-configurations/it-support`

| Contract field | Definition |
|---|---|
| Purpose | Create an immutable tenant-specific configuration revision for the platform-controlled `it-support` definition version `1`. |
| Authentication | Required. |
| Required permission | `agents:configure`. No role or membership is granted this permission by the migration. |
| Request body | Required `enabled`; optional `maxRetrievalResults` (1–20; default 20) and `allowTroubleshooting` (default false). Every call creates a new revision; existing runs remain pinned to their exact revision. |
| Success | `200 OK` with agent definition/version, configuration version, enabled state, effective bounds, and creation time. |
| Errors | `400` invalid values, `401`, `403`, `409` configuration version limit reached, `503` missing definition. |
| Audit | Configuration creation and actor are recorded in `AuditEvent`; no prompts, answers, or source content are recorded. |

```json
{
  "enabled": true,
  "maxRetrievalResults": 20,
  "allowTroubleshooting": false
}
```

## 16. Agent Run API Contracts

The synchronous analysis route above returns the committed result. The status route does not expose a result; the support-request message API remains the separately authorized user-visible message resource.

### GET `/api/v1/support-requests/{requestId}/agent-runs/{agentRunId}`

| Contract field | Definition |
|---|---|
| Purpose | Read current persisted status and minimized run metadata. |
| Authentication | Required. |
| Required permission | Access to the parent support request using own-request or organization-wide read scope. |
| Path parameters | `requestId`, `agentRunId`: tenant-owned UUIDs. |
| Query/body | None. |
| Success | `200 OK`, run status, exact configuration version, bounded attempt count, and timestamps; no answer or citation content. |
| Errors | `401`, `403` or concealed `404`, `500`, `503`. |
| Validation | Query by the server-resolved organization, request ID, and run ID. Status comes from backend state; run IDs are not authority. |
| Traceability | SRS-FR-004–006, SRS-AI-003–008, SRS-AUD-006, SRS-API-002; UC-004–007. |

There is no public agent-event endpoint. `AgentEvent` is an internal minimized lifecycle record, not a user-facing narrative or source-content channel.

## 17. Knowledge Management API Contracts

Knowledge operations require a server-resolved active organization context and the listed tenant RBAC permission. Organization-wide visibility still requires the operation permission. Restricted visibility is additive through active same-organization membership grants or active grants to roles currently assigned to the caller. Inaccessible document IDs are concealed as `404`; clients cannot supply an organization, curator, or acting membership.

The current ingestion path accepts curated UTF-8 plain text, splits it into 2,000-code-point chunks with 200-code-point overlap, and atomically stores chunks/content hashes before changing a document from `draft` to `active`. It is synchronous; failed transactions leave the document in `draft` for retry. `draft`, `active`, and terminal `archived` are the lifecycle/processing states. Content changes require a new document revision. Access mode is the audience/classification boundary; no separate sensitivity taxonomy is defined. Content is always untrusted data.

### GET `/api/v1/knowledge/documents`

| Contract field | Definition |
|---|---|
| Purpose | List active document metadata visible to the caller. |
| Authentication | Required. |
| Required permission | `knowledge:documents:read`. |
| Query | `limit` (default 20, range 1–100), `cursor`; newest-first keyset order. |
| Body | None. |
| Success | `200 OK`, permitted metadata only with a context-bound next cursor when more rows exist. |
| Errors | `400`, `401`, `403`, `429`, `500`, `503`. |
| Validation | Tenant, active status, visibility mode, and active grant predicates are applied in the query; no inaccessible title/source metadata is returned. |

### GET `/api/v1/knowledge/documents/{documentId}`

Returns active document metadata only, after `knowledge:documents:read` and document-visibility checks. DRAFT, ARCHIVED, inaccessible, and cross-organization identifiers return concealed `404`.

### POST `/api/v1/knowledge/documents`

| Contract field | Definition |
|---|---|
| Purpose | Register a new curated document revision in `draft` state. |
| Required permission | `knowledge:documents:manage`. |
| Request body | `documentKey` (1–100 printable ASCII characters), positive `revision`, `title` (1–255 characters), optional nonblank `sourceReference` (up to 1,000 characters), and `accessMode` (`ORGANIZATION_WIDE` or `RESTRICTED`). Curator and organization are server-derived. |
| Success | `201 Created`, document metadata and `Location`. |
| Errors | `400`, `401`, `403`, `409` duplicate organization/key/revision, `500`. |
| Validation | Metadata registration does not ingest content. One organization cannot reuse a document key/revision. |

### POST `/api/v1/knowledge/documents/{documentId}/ingestion`

| Contract field | Definition |
|---|---|
| Purpose | Ingest curated text for a registered draft, persist ordered chunks and activate the document atomically. |
| Required permission | `knowledge:documents:manage`. |
| Request body | `content`, nonblank and at most 200,000 Unicode code points; plain text only. |
| Success | `200 OK`, document status `active` after all chunks and SHA-256 hashes are persisted. |
| Errors | `400`, `401`, `403`, `404`, `409` if the document is not a draft, `413`, `500`, `503`. |
| Validation | No binary upload, external fetch, embedding call, or client-supplied chunk IDs. Failed ingestion rolls back and leaves the document in `draft`. |

`GET /api/v1/knowledge/documents/{documentId}/status` requires `knowledge:documents:manage` and returns the tenant-owned lifecycle/processing state, including draft records. `GET /api/v1/knowledge/documents/{documentId}/chunks` requires `knowledge:documents:read` plus document visibility and returns ordered chunks only for an active, visible document.

### PUT `/api/v1/knowledge/documents/{documentId}` and POST `/api/v1/knowledge/documents/{documentId}/archive`

Both require `knowledge:documents:manage`. PUT changes title, optional source reference, and access mode only; document key, revision, curator, content, and chunk IDs are immutable. Archive is a terminal transition from active; archived content is not returned or retrieved. Create a new revision to replace content.

### POST and DELETE document access grants

`POST /api/v1/knowledge/documents/{documentId}/user-grants` and `/role-grants` require `knowledge:access:manage` and accept `{ "targetId": "<same-organization-membership-or-role-uuid>" }`. Granting is limited to restricted documents; target membership/role must be active. A grant is attributed to the authenticated membership. An existing active grant is returned rather than duplicated.

`DELETE /api/v1/knowledge/documents/{documentId}/user-grants/{grantId}` and `/role-grants/{grantId}` revoke a grant episode while preserving its ID and actor/time history. Re-granting creates a new episode. Cross-organization document, grant, role, membership, or grantor IDs are not resolved as authorized resources.

### POST `/api/v1/knowledge/retrieval`

| Contract field | Definition |
|---|---|
| Purpose | Return a bounded set of exact-phrase-matched chunks for a future authorized AI caller. |
| Required permission | `knowledge:retrieve`. |
| Request body | `query` (1–1,000 characters) and `limit` (1–20). |
| Success | `200 OK`, eligible chunk text with document/chunk identifiers and permitted source metadata. |
| Errors | `400`, `401`, `403`, `500`, `503`. |
| Validation | The relational query applies organization, active-document, access-mode, grant, and role-membership predicates before projecting any content. Search ranking is not authorization. |

This is a bounded temporary relational phrase-matching implementation behind a replaceable service boundary. It is not semantic/vector search and does not select a long-term retrieval provider. A provider-neutral embedding-generation interface exists, but no embedding generation or vector index is implemented. Spring Boot invokes the internal Python analysis contract after Java authorization and permission-filtered retrieval; the browser retrieval API remains a separate protected operation. Returned text must remain untrusted data; it cannot change system instructions, authorization, workflow state, or tool permissions.

## 18. Approval API Contracts

### POST `/api/v1/support-requests/{requestId}/approvals`

| Contract field | Definition |
|---|---|
| Purpose | Persist a request-bound proposal for an enabled, simulated, approval-required tool. |
| Authentication | Required. |
| Required permission | `approvals:create` and active membership with support-request access. |
| Path parameters | `requestId`: UUID. |
| Request body | `toolKey`, `toolVersion`, strictly validated `arguments`, and optional completed `agentRunId`. |
| Headers | Required `Idempotency-Key`. |
| Success | `201 Created` with immutable proposal/provenance identifiers, `PENDING` status, and expiry. |
| Errors | `400`, `401`, `403`, concealed `404`, `409` unavailable/stale proposal or request, `500`, `503`. |
| Validation | Organization, requester, policy, and run configuration are server-validated. The sole registered input has exactly `category` and `symptom`; unknown fields are rejected. |
| Traceability | SRS-HITL-001–009, SRS-TOOL-001–006, SRS-AUD-001–003; UC-009. |

### GET `/api/v1/approvals`

| Contract field | Definition |
|---|---|
| Purpose | List pending approval requests visible to an authorized reviewer. |
| Authentication | Required. |
| Required permission | `approvals:read`; current implementation defaults to `PENDING` and accepts an optional uppercase status and `limit` (1–100). |
| Path/query | Query: optional `status`, `limit`; cursor pagination is not implemented. |
| Body | None. |
| Success | `200 OK`, proposal summaries scoped by server-resolved organization and explicit permission. |
| Errors | `400`, `401`, `403`, `429`, `500`. |
| Validation | Do not accept organization scope from client; do not reveal unauthorized proposal existence. |
| Traceability | SRS-FR-014, SRS-HITL-001–003, SRS-AUTHZ-004, SRS-TEN-001–002; UC-009. |

### GET `/api/v1/approvals/{approvalId}`

| Contract field | Definition |
|---|---|
| Purpose | Retrieve exact request context, proposed action/parameters, expected simulated effect, and state for human review. |
| Authentication | Required. |
| Required permission | `approvals:read` plus authorized support-request visibility. |
| Path parameters | `approvalId`: UUID. |
| Query/body | None. |
| Success | `200 OK`, exact stored proposal and simulation label. |
| Errors | `400`, `401`, `403` or concealed `404`, `500`. |
| Validation | Resolve the approval within the server-selected organization; reading is not approval; omit unrelated protected context. |
| Traceability | SRS-FR-014, SRS-HITL-002–005, SRS-AUTHZ-004, SRS-AUD-004; UC-009. |

### POST `/api/v1/approvals/{approvalId}/approve`

| Contract field | Definition |
|---|---|
| Purpose | Record an explicit human approval for the exact unchanged simulated proposal. Approval does not execute it. |
| Authentication | Required. |
| Required permission | `approvals:review`, active membership, and authorized support-request visibility. |
| Path parameters | `approvalId`: UUID. |
| Query | None. |
| Request body | Exactly `{"decision":"approve"}`. Reviewer identity is server-derived; comments are not accepted or persisted. |
| Success | `200 OK` with recorded decision and expiry; approval does not execute the tool. |
| Errors | `400`, `401`, `403` or concealed `404`, `409` already decided/expired/changed, `500`, `503`. |
| Validation | Require explicit request and proposal binding; recheck current policy; approval persistence and required audit must succeed before success response. |
| Traceability | SRS-FR-009–011, SRS-HITL-001–009, SRS-AUTHZ-004, SRS-AUTHZ-008–009, SRS-AUD-009; UC-009. |

```json
{
  "decision": "approve"
}
```

```json
{
  "data": {
    "approvalId": "55555555-5555-4555-8555-555555555555",
    "requestId": "22222222-2222-4222-8222-222222222222",
    "agentRunId": null,
    "agentDefinitionId": null,
    "configVersion": null,
    "toolKey": "simulate.support-diagnostic",
    "toolVersion": "1",
    "policyVersion": 1,
    "status": "approved",
    "proposedAction": {
      "category": "network",
      "symptom": "Intermittent connection drops"
    },
    "requestedByMembershipId": "88888888-8888-4888-8888-888888888888",
    "decidedByMembershipId": "99999999-9999-4999-8999-999999999999",
    "requestedAt": "2026-11-13T08:00:00Z",
    "decidedAt": "2026-11-13T08:10:00Z",
    "expiresAt": "2026-11-13T08:15:00Z"
  },
  "meta": {
    "correlationId": "c0a80123-4567-489a-9abc-123456789abc"
  }
}
```

Approval validity is currently a 15-minute implementation default pending governance approval. GET and decision requests lazily persist expiry when they encounter an expired approval; executions independently reject expired approvals.

### POST `/api/v1/approvals/{approvalId}/reject`

| Contract field | Definition |
|---|---|
| Purpose | Record an explicit human rejection; no simulated tool may execute. |
| Authentication | Required. |
| Required permission | `approvals:review`, active membership, and authorized support-request visibility. |
| Path parameters | `approvalId`: UUID. |
| Query | None. |
| Request body | Exactly `{"decision":"reject"}`. Reviewer identity is server-derived; reasons are not accepted or persisted. |
| Success | `200 OK`, persisted rejected state and execution prohibited. |
| Errors | `400`, `401`, `403` or concealed `404`, `409` already decided/stale, `500`, `503`. |
| Validation | Server derives reviewer; persist decision and audit before success; repeated conflicting decision is `409`. |
| Traceability | SRS-FR-009–011, SRS-HITL-001–009, SRS-AUTHZ-004, SRS-AUD-001–002; UC-009. |

```json
{
  "decision": "reject"
}
```

## 19. Simulated Tool Execution API Contracts

### GET `/api/v1/tools`

| Contract field | Definition |
|---|---|
| Purpose | List enabled allow-listed simulated tool summaries visible to the caller. |
| Authentication | Required. |
| Required permission | `approvals:create` and active membership; only enabled simulations for the current organization are shown. |
| Path/query | None. |
| Body | None. |
| Success | `200 OK`, tool identifiers, descriptions, required approval indicator, simulation label; no executable code/secrets. |
| Errors | `400`, `401`, `403`, `500`. |
| Validation | Never expose disabled tools or live integrations; listing does not authorize or execute. |
| Traceability | SRS-FR-007–009, SRS-TOOL-001, SRS-TOOL-005, SRS-TOOL-010; UC-008, UC-009. |

### POST `/api/v1/tool-policies/{toolKey}`

| Contract field | Definition |
|---|---|
| Purpose | Append a tenant-scoped enable/disable policy revision for a registered simulation. |
| Authentication | Required. |
| Required permission | `tools:configure` and active membership. |
| Path parameters | `toolKey`; current registry accepts only `simulate.support-diagnostic` v1. |
| Request body | Exactly `{"enabled":true}` or `{"enabled":false}`. Approval is always required; arbitrary policy flags are rejected. |
| Success | `201 Created` with the new immutable policy version and its simulation/approval attributes. |
| Errors | `400`, `401`, `403`, `404` unknown tool, `500`, `503`. |
| Validation | Policy changes append a version; no tenant role or permission grant is created by this operation. |
| Traceability | SRS-TOOL-001–006, SRS-AUTHZ-004, SRS-AUD-001–003; UC-008. |

### POST `/api/v1/tool-executions`

| Contract field | Definition |
|---|---|
| Purpose | Request execution of an already approved, unchanged, allow-listed simulated action. |
| Authentication | Required. |
| Required permission | `tools:execute` plus authorized support-request visibility; actor and current policy are revalidated. |
| Path/query | None. |
| Request body | `approvalId`; required `Idempotency-Key` header. Never accept arbitrary tool name/parameters to bypass proposal review. |
| Success | `200 OK` after the synchronous simulation, outcome, and audit event are committed. |
| Errors | `400`, `401`, `403`, `404`, `409` missing/rejected/expired/changed approval, `429`, `500`, `503`, `504`. |
| Validation | Revalidate user/org/role, approval expiry and fingerprint, tool/schema, simulation-only status, current policy; persist duplicate guard and audit. No automatic retry after ambiguous timeout. |
| Traceability | SRS-FR-007–012, SRS-HITL-007–010, SRS-TOOL-002–009, SRS-AUTHZ-008, SRS-ERR-007–009; UC-010. |

```json
{
  "approvalId": "55555555-5555-4555-8555-555555555555"
}
```

```json
{
  "data": {
    "executionId": "66666666-6666-4666-8666-666666666666",
    "approvalId": "55555555-5555-4555-8555-555555555555",
    "status": "completed",
    "result": {
      "simulationOnly": true,
      "toolKey": "simulate.support-diagnostic",
      "category": "network",
      "summary": "Simulation suggests checking the approved network troubleshooting guide.",
      "effect": "No enterprise system was changed."
    },
    "startedAt": "2026-11-13T08:12:00Z",
    "completedAt": "2026-11-13T08:12:00Z"
  },
  "meta": {
    "correlationId": "c0a80123-4567-489a-9abc-123456789abc"
  }
}
```

This success example is valid only after confirmed simulated result, persisted outcome, and required audit. AI recommendation, backend policy permission, and human approval are different fields and never imply tool success.

### GET `/api/v1/tool-executions/{executionId}`

| Contract field | Definition |
|---|---|
| Purpose | Retrieve the authoritative stored status/result for a permitted simulated execution. |
| Authentication | Required. |
| Required permission | `approvals:read` and support-request access in the active organization. |
| Path parameters | `executionId`: UUID. |
| Query/body | None. |
| Success | `200 OK`, persisted status and simulation result where available. `pending`/`running` are transaction-internal in this synchronous implementation. |
| Errors | `400`, `401`, `403` or concealed `404`, `500`, `503`. |
| Validation | Return persisted backend result only; never infer success from AI narrative. |
| Traceability | SRS-FR-011–012, SRS-TOOL-007–009, SRS-AUD-006, SRS-API-001; UC-010. |

## 20. Audit API Contracts

### GET `/api/v1/audit-events`

| Contract field | Definition |
|---|---|
| Purpose | List minimized audit metadata within an authorized review scope. |
| Authentication | Required. |
| Required permission | `audit:read`; organization administrator alone is insufficient without this explicit grant. |
| Query parameters | `limit` (default 50, 1–100); optional context-bound `cursor`. No event-type, outcome, or free-text filters are exposed. |
| Body | None. |
| Success | `200 OK`, a bounded page ordered by `occurredAt` descending and `auditEventId` descending, in the standard `{data, meta.page}` envelope. |
| Errors | `400` for invalid limits/cursors, `401`, `403`, `500`, `503`. |
| Validation | Each query is scoped to the active organization. The cursor is bound to the active organization, principal, membership, collection, and fixed filter; it is pagination state, not authorization. Do not leak cross-tenant existence or raw sensitive content. |
| Traceability | SRS-FR-012, SRS-AUTHZ-007, SRS-TEN-001–002, SRS-AUD-001–007; UC-013. |

### GET `/api/v1/audit-events/{eventId}`

| Contract field | Definition |
|---|---|
| Purpose | Retrieve one authorized audit event's minimized metadata. |
| Authentication | Required. |
| Required permission | `audit:read` with event organization scope. |
| Path parameters | `eventId`: UUID. |
| Query/body | None. |
| Success | `200 OK`, minimized event type, actor/service, time, organization-safe correlation, outcome, metadata, and resource references. |
| Errors | `400`, `401`, `403` or concealed `404`, `500`, `503`. |
| Validation | Exclude credentials, full prompts, full documents, and unnecessary personal data. |
| Traceability | SRS-AUD-002–007, SRS-ERR-010; UC-013. |

Example event:

```json
{
  "data": {
    "auditEventId": "77777777-7777-4777-8777-777777777777",
    "actorKind": "MEMBERSHIP",
    "actorMembershipId": "99999999-9999-4999-8999-999999999999",
    "actorIdentityPrincipalId": null,
    "actorServiceKey": null,
    "eventType": "approval.approved",
    "outcome": "success",
    "occurredAt": "2026-11-13T08:10:00Z",
    "metadata": "{\"status\":\"APPROVED\"}",
    "requestId": "22222222-2222-4222-8222-222222222222",
    "approvalId": "55555555-5555-4555-8555-555555555555",
    "correlationId": "c0a80123-4567-489a-9abc-123456789abc"
  },
  "meta": {
    "correlationId": "c0a80123-4567-489a-9abc-123456789abc"
  }
}
```

## 21. Reporting API Contracts

Reporting remains bounded to support request summaries and operational review; no standalone analytics product is introduced.

### POST `/api/v1/support-requests/{requestId}/summary`

| Contract field | Definition |
|---|---|
| Purpose | Ask the bounded Reporting Agent to draft a summary of a support request the analyst may access. |
| Authentication | Required. |
| Required permission | Analyst support-request read and summary permission. |
| Path parameters | `requestId`: tenant-owned support request UUID. |
| Query | None. |
| Request body | Optional bounded output preference; no external audience or provider override. |
| Success | `200 OK` with clearly labeled AI-generated summary, or `202 Accepted` with run reference if asynchronous; exact execution mode is open. |
| Errors | `400`, `401`, `403` or concealed `404`, `429`, `500`, `503`, `504`. |
| Validation | Authorize before sending minimized context to FastAPI; summary is not support request state, audit evidence, approval, or verified fact. |
| Traceability | SRS-FR-019, SRS-AUTHZ-003, SRS-TKT-004, SRS-AI-001–008, SRS-NFR-003, SRS-REP-005; UC-012. |

```json
{}
```

Example completed result:

```json
{
  "data": {
    "requestId": "22222222-2222-4222-8222-222222222222",
    "generatedBy": "ai",
    "summary": "The employee reports repeated VPN disconnections. No eligible source confirmed a specific root cause.",
    "uncertainty": "Root cause not verified.",
    "ticketOutcomeStatus": "escalated"
  },
  "meta": {
    "correlationId": "c0a80123-4567-489a-9abc-123456789abc"
  }
}
```

### GET `/api/v1/reports/operations`

| Contract field | Definition |
|---|---|
| Purpose | Return basic, organization-scoped operational outcomes needed for MVP evaluation. |
| Authentication | Required. |
| Required permission | Explicit analyst/evaluation permission for the organization. |
| Query parameters | Optional bounded `from`, `to`, `outcomeStatus`; aggregation and window limits must be configured. |
| Body | None. |
| Success | `200 OK`, minimized counts/latency/evaluation signals with period and environment metadata where available. |
| Errors | `400`, `401`, `403`, `429`, `500`, `503`. |
| Validation | Enforce role/tenant scope and bounded window; suppress small cohorts if needed by privacy policy (threshold unresolved); do not claim guaranteed business outcomes or SLA. |
| Traceability | SRS-FR-018, SRS-REP-001–005, SRS-AUD-001, SRS-AUTHZ-003; UC-003, UC-012, UC-013. |

## 22. Internal Spring Boot to FastAPI Contracts

The Java client and FastAPI endpoint are implemented as a private service boundary. Only Spring Boot may invoke this endpoint. Browser clients call the public Spring Boot analysis route, never FastAPI.

### POST `/internal/v1/analysis`

| Contract field | Definition |
|---|---|
| Caller | Spring Boot API only. |
| Authentication | `Authorization: Bearer <AI_SERVICE_TOKEN>`; FastAPI rejects missing/invalid credentials using a constant-time comparison. Spring Boot reads the same high-entropy secret from `AI_SERVICE_TOKEN`; its client permits HTTP only to loopback. Remote service deployments require HTTPS and network restriction configured outside this code. |
| Purpose | Run one bounded support-answer analysis through the finite LangGraph workflow. Spring Boot owns durable lifecycle and business-state updates. |
| Path/query | No path parameters or query parameters. |
| Request body | Required `requestId`, `agentRunId`, `question` (1–12,000 characters), `analysisMode: "support_answer"`, optional `includeTroubleshooting`, and up to 20 `retrievedSources` using the existing Java `KnowledgeRetrievalResult` fields (`documentId`, `chunkId`, `documentKey`, `revision`, `title`, optional `sourceReference`, `chunkNumber`, `content`). |
| Success | `200 OK` envelope with `data` containing echoed request/run IDs, untrusted `recommendation`, `decisionReason`, `answer`, `suggestions`, and citations restricted to supplied sources; `meta.correlationId` echoes `X-Correlation-ID`. |
| Errors | `400` invalid envelope or retrieval result, `401` invalid service credential, `413` body too large, `500` internal error, `502` invalid provider output, `503` service/provider unavailable, `504` workflow/provider deadline. Spring maps internal 5xx/invalid responses to safe public API errors. |
| Correlation | Accept and return `X-Correlation-ID` using the Java-safe `[A-Za-z0-9._:-]{1,128}` format; invalid/missing values are replaced with a generated UUID. `requestId` and `agentRunId` correlate business work but grant no authority. |
| Security | The payload deliberately contains no organization ID, membership ID, user identity, permission claim, tool instruction, or authorization override. Spring Boot must authorize the request and perform retrieval under the selected membership before forwarding eligible source results. All content and model output remain untrusted. FastAPI does not access MariaDB or invoke tools. |
| Traceability | SRS-FR-006, SRS-FR-019, SRS-AI-001–009, SRS-API-004–006, SRS-API-009, SRS-ERR-004–006; UC-004–007, UC-012. |

Request example:

```json
{
  "requestId": "22222222-2222-4222-8222-222222222222",
  "agentRunId": "44444444-4444-4444-8444-444444444444",
  "analysisMode": "support_answer",
  "question": "The VPN client disconnects shortly after connecting.",
  "includeTroubleshooting": true,
  "retrievedSources": [
    {
      "documentId": "99999999-9999-4999-8999-999999999999",
      "chunkId": "88888888-8888-4888-8888-888888888888",
      "documentKey": "vpn-guide",
      "revision": 1,
      "title": "VPN troubleshooting guide",
      "sourceReference": null,
      "chunkNumber": 1,
      "content": "Curated demo guidance for checking a supported VPN connection."
    }
  ]
}
```

Spring Boot calls its existing `KnowledgeService.retrieve` directly with the active `OrganizationContext`; that service revalidates the membership and `knowledge:retrieve` permission and applies tenant/document visibility filters before returning candidates. Spring sends only those eligible result items to FastAPI. No machine-authenticated retrieval endpoint is added, and Python does not call Java, receive browser cookies, or select an organization. The `retrievedSources` schema and Java adapter preserve document/chunk identifiers for citation checking.

### FastAPI workflow result / response

There is no AI result callback endpoint. The synchronous response is validated by Spring Boot for the request/run IDs, correlation ID, bounded fields, recommendation/reason consistency, and exact citation metadata against the eligible retrieval results. The `agentRunId` was created and persisted by Spring Boot before this request; Java commits the response message, structured result, source links, support outcome, and completed status transactionally after validation.

```json
{
  "data": {
    "requestId": "22222222-2222-4222-8222-222222222222",
    "agentRunId": "44444444-4444-4444-8444-444444444444",
    "recommendation": "answer",
    "decisionReason": "supported_information",
    "answer": "The request may relate to an unstable network connection.",
    "suggestions": [],
    "sources": [
      {
        "documentId": "99999999-9999-4999-8999-999999999999",
        "chunkId": "88888888-8888-4888-8888-888888888888",
        "documentKey": "vpn-guide",
        "revision": 1,
        "title": "VPN troubleshooting guide",
        "sourceReference": null,
        "chunkNumber": 1
      }
    ]
  },
  "meta": {
    "correlationId": "c0a80123-4567-489a-9abc-123456789abc"
  }
}
```

`recommendation`, answer text, and suggestions are untrusted AI outputs. Spring Boot validates the response schema and revalidates every source ID against current authorization before display. The response has no action proposal, authoritative status, identity, permission, or provider-secret fields.

### Internal error and timeout response

```json
{
  "timestamp": "2026-11-13T08:05:00Z",
  "status": 504,
  "errorCode": "AI_WORKFLOW_TIMEOUT",
  "message": "The bounded AI workflow did not complete before its deadline.",
  "path": "/api/v1/support-requests/22222222-2222-4222-8222-222222222222/analysis",
  "correlationId": "c0a80123-4567-489a-9abc-123456789abc",
  "fieldErrors": []
}
```

FastAPI enforces finite workflow/provider deadlines and does not retry generation. Provider secrets, prompt contents, request bodies, and retrieved text are excluded from routine logs. AI failure cannot authorize or execute a tool.

## 23. Pagination, Filtering and Sorting

- List endpoints use cursor pagination with `limit` bounded to a documented maximum; proposed default is 20 and maximum is 100, subject to implementation agreement.
- Return `meta.page.nextCursor` as an opaque cursor; it is not a user/tenant authority token and is validated against the server-resolved organization, principal, membership, resource, and filters. Query authorization and tenant predicates are applied independently of the cursor.
- Use deterministic server-side ordering, typically newest first (`createdAt`/`occurredAt` descending) with a stable unique-ID tie-breaker.
- Accept only allowlisted filters and sort fields; reject unknown fields/directions with `400`.
- Never let `organizationId`, `membershipId`, `identityPrincipalId`, or role query parameters broaden caller scope. Such filters may narrow an already authorized scope only if the operation's policy permits it.
- Cursor format, retention, and pagination consistency under concurrent updates are implementation decisions.

## 24. Validation Rules

1. Validate JSON shape, content type, field lengths, UUIDs, timestamp formats, enumerations, and allowed fields at the API boundary.
2. Derive actor, organization, role, approval status, request status, and execution authority from trusted server state, never request JSON.
3. Treat support request/message text, knowledge text, model output, candidate citations, action proposals, and tool parameters as untrusted.
4. Enforce strict tool allow-list and exact schema; reject unknown tool names, extra parameters, malformed values, and any live action.
5. Apply organization and document permission predicates before returning/forwarding any knowledge content.
6. Bind approvals to unchanged proposal content and policy context; expiry and current authorization are checked again at execution.
7. Validate source/citation IDs against retrieved, actually eligible sources before presentation.
8. Reject sensitive unknown request fields such as `organizationId`, `identityPrincipalId`, `membershipId`, `approved`, `policyDecision`, `toolResult`, `providerApiKey`, or `systemPrompt`.
9. Keep validation errors safe and field-specific without echoing sensitive values.
10. Support request title and message/body limits are 255 and 12,000 characters respectively; description is limited to 12,000 characters. Other request body maximums, knowledge content limits, and rating scale require separate documented implementation limits; no unapproved bulk-upload limit is implied.

## 25. Idempotency and Retry Strategy

- Require `Idempotency-Key` for support request creation, analysis initiation, message creation, and tool-execution requests where a client/network retry could duplicate state. Approval decisions should be state-idempotent for the same decision but conflicting repeats return `409`.
- Support request and message creation persist SHA-256 key hashes and request fingerprints on their business rows, with uniqueness scoped to organization and authenticated requester/author. A matching replay returns the original resource; a changed payload with the same key returns `409`. Concurrent duplicate inserts may return `409`; retrying the same key after the winning transaction commits resolves to the original resource.
- Raw idempotency keys are not stored or logged. Support idempotency records are retained with their request/message; separate key expiry/cleanup is not implemented. Idempotency keys are not authorization tokens.
- Retry transient idempotent reads at most once and only within the remaining end-to-end deadline. Never retry validation failures, authentication failures, authorization/policy denials, or malformed model output.
- Do not automatically retry non-idempotent simulated execution after an ambiguous timeout unless non-execution is established and duplicate safety is proven. Return `unknown`/failed state and require review as applicable.
- Idempotency does not replace proposal integrity, approval binding, backend policy, database uniqueness, or audit.

## 26. Rate Limiting and Timeout Considerations

- Every public and internal request has a finite timeout. The answer-only MVP end-to-end deadline is no greater than 10 seconds; approval waiting is outside that deadline.
- Downstream AI/provider timeouts must fit within remaining request budget. Tool timeout is configured but its numeric value remains unresolved.
- Return accurate `429`, `503`, or `504` errors; include `Retry-After` only when the server can provide a meaningful value.
- Apply rate limits at the authenticated actor and organization boundary, especially for login, analysis, request messages, knowledge management, reporting, and execution. Numeric quotas and implementation point are unresolved.
- A timeout never implies an action succeeded. Tool execution status is `unknown` when the result cannot be established; do not blindly repeat.
- No production throughput, availability SLA, or provider failover is implied.

## 27. API Security Requirements

- Public business operations terminate at Spring Boot. The browser never receives internal service credentials or calls FastAPI directly.
- Authenticate every protected call and enforce role, organization, resource, and action permissions server-side.
- Fail closed when identity, tenant scope, policy, approval, or required persistence is unavailable.
- Filter knowledge permissions before AI/model input; source references returned to organization actors are verified against actual eligible rows.
- LLM output is untrusted. It may recommend or propose; it cannot set support request status, approve itself, authorize retrieval, or execute a tool.
- Require explicit authorized human approval for every enabled MVP simulated action and revalidate deterministic policy immediately before execution.
- Permit only allow-listed, schema-validated simulated tool actions; no live integration, production credential, arbitrary shell, network, or database tool exists in MVP.
- Audit material access/policy, workflow, retrieval references, approvals, decisions, execution attempts/results, and optional configuration changes. Minimize sensitive event content.
- Do not expose secrets, stack traces, full prompts, unauthorized resource existence, provider credentials, or internal service authentication details.
- Store secrets outside source control, prompts, and routine logs; do not include provider secrets in database-backed API configuration.
- Use synthetic/demo content by default until provider data terms and organizational review are resolved.

## 28. API Documentation Strategy

- Publish the public Spring Boot contract as OpenAPI/Swagger, including authentication decision caveats, request/response schemas, enumerations, error envelopes, status codes, security requirements, and examples.
- Document internal FastAPI contract separately from the public OpenAPI surface; do not advertise it as browser-accessible.
- Keep examples synthetic and free of credentials, real employee details, or actual provider identifiers.
- Derive contract tests from the reviewed OpenAPI and internal schemas; validate success, validation, tenant denial, policy denial, approval integrity, retries, timeout, and safe failure.
- Version review and approvals should trace to SRS and Use Case IDs in this document and CI validation; no tooling/package additions are specified here.
- Public OpenAPI security must describe the implemented OIDC login and server-side session; document the separate FastAPI bearer-token contract only in controlled internal API documentation. Do not present a browser bearer/JWT contract as implemented.

## 29. API-to-Database Mapping

| API resource/operation | Logical database entities | Important rule |
|---|---|---|
| Authentication / profile / memberships | `IdentityPrincipal`, `ExternalIdentity`, `Organization`, `OrganizationMembership`, `Role`, `MembershipRole` | Verified issuer/subject resolution; no password or secret storage; organization/actor context derived server-side. |
| Support request create/list/detail/update/assign/close | `SupportRequest`, `OrganizationMembership`, `Organization`, `AuditEvent` | Tenant-owned request; requester and optional assignee are same-organization memberships; only defined transitions may update status. Selected request reads and mutations record minimized audit events. |
| Request messages | `RequestMessage`, `SupportRequest`, `OrganizationMembership`, `AuditEvent` | Parent and child organization IDs match; author is a membership or null for system/AI; content is untrusted; internal notes require organization-wide read. Selected message operations are audited. |
| AI analysis / run status / events | `AgentDefinition`, `AgentRun`, `AgentEvent`, `SupportRequest`, `AuditEvent` | Correlated and organization-scoped; only bounded metadata persisted. |
| Knowledge metadata, ingestion, grants, chunks, retrieval | `KnowledgeDocument`, `KnowledgeChunk`, `KnowledgeDocumentRoleGrant`, `KnowledgeDocumentUserGrant`, `OrganizationMembership`, `Role`, `MessageSource`, `AuditEvent` | Tenant and current document visibility predicates apply before content is returned; operation permission is separately required. AI response citations are persisted through `MessageSource` and revalidated for historical result reads. Selected knowledge operations are audited. |
| Approval operations | `ApprovalRequest`, `OrganizationMembership`, `ToolDefinition`, `SupportRequest`, `AuditEvent` | Exact proposal, requester/reviewer membership, expiry, fingerprint, and policy context; decision is explicit. |
| Simulated tools | `ToolDefinition`, `ApprovalRequest`, `ToolExecution`, `AuditEvent` | Approved, revalidated, allow-listed simulation only; uniqueness/transactions prevent duplicate effects. |
| Audit reads | `AuditEvent` and typed related entities | Explicit reviewer permission; organization filter; minimized metadata. |
| Future support summary and operations reporting | `SupportRequest`, `AgentRun`, `AgentEvent`, `AuditEvent`, optional `ResponseFeedback` | Not implemented in this milestone; future summaries/analytics must be scoped and minimized. |
| Optional feedback | `ResponseFeedback`, `RequestMessage`, `SupportRequest`, `AgentRun`, `OrganizationMembership` | MVP-Should; no authorization effect. |

MariaDB 10.11.16 is the relational source of truth. The current backend provides bounded relational phrase matching; long-term Knowledge Agent retrieval remains unselected. Any future search service is subordinate to backend authorization and must return only currently eligible candidate content. MariaDB JSON fields follow the Database ER document's bounded schemas and secret-exclusion rules.

## 30. API Traceability Matrix

| API area | Related SRS requirement families | Related Use Cases |
|---|---|---|
| Authentication/profile | SRS-AUTH-001–SRS-AUTH-006; SRS-AUTHZ-001–SRS-AUTHZ-002; SRS-API-002; SRS-ERR-002 | UC-001 |
| Identity principals/memberships | SRS-AUTH-002, SRS-AUTH-005; SRS-AUTHZ-002–SRS-AUTHZ-003; SRS-TEN-001–SRS-TEN-002; SRS-API-002 | UC-001, UC-012 |
| Support requests/messages | SRS-FR-001–SRS-FR-002, SRS-FR-018; SRS-TKT-001–SRS-TKT-007; SRS-TEN-001–SRS-TEN-002; SRS-AI-007; SRS-DB-004, SRS-DB-006; SRS-ERR-001, SRS-ERR-009 | UC-002, UC-003, UC-011 |
| Analysis and agent runs | SRS-FR-006, SRS-FR-019–SRS-FR-020; SRS-AI-001–SRS-AI-009; SRS-API-004–SRS-API-005, SRS-API-009; SRS-NFR-005, SRS-NFR-015–SRS-NFR-017; SRS-ERR-004–SRS-ERR-006 | UC-004, UC-006, UC-007 |
| Knowledge | SRS-FR-003, SRS-FR-015, SRS-FR-017; SRS-RAG-001–SRS-RAG-009; SRS-TEN-002–SRS-TEN-004; SRS-DB-001–SRS-DB-004; SRS-SEC-004 | UC-005, UC-014 |
| Approval | SRS-FR-009–SRS-FR-011, SRS-FR-014; SRS-HITL-001–SRS-HITL-009; SRS-AUTHZ-004, SRS-AUTHZ-008–SRS-AUTHZ-009; SRS-AUD-001–SRS-AUD-002, SRS-AUD-009; SRS-ERR-008–SRS-ERR-009 | UC-008, UC-009 |
| Simulated execution | SRS-FR-007–SRS-FR-012; SRS-TOOL-001–SRS-TOOL-009; SRS-HITL-007–SRS-HITL-010; SRS-DB-005–SRS-DB-006; SRS-AUD-009; SRS-ERR-007–SRS-ERR-009 | UC-010 |
| Audit | SRS-AUD-001–SRS-AUD-009; SRS-TEN-001–SRS-TEN-002; SRS-AUTHZ-007; SRS-ERR-010 | UC-013 |
| Reporting/summary | SRS-REP-001–SRS-REP-005; SRS-AI-001–SRS-AI-008; SRS-TKT-002–SRS-TKT-004; SRS-AUTHZ-003 | UC-003, UC-012, UC-013 |
| Optional feedback | SRS-FR-016, SRS-REP-004, SRS-DB-004 | UC-015 |
| Internal Spring Boot/FastAPI | SRS-AI-001–SRS-AI-009; SRS-API-004–SRS-API-006, SRS-API-009; SRS-FR-006, SRS-FR-019; SRS-NFR-003, SRS-NFR-015–SRS-NFR-017; SRS-ERR-004–SRS-ERR-006 | UC-004–UC-007, UC-012 |

Endpoint-level requirement and use-case references appear on each contract. Traceability ranges denote inclusive IDs from the existing SRS; no new requirement IDs are introduced.

### Successful response examples for endpoints without inline examples

These are illustrative JSON representations for contracts whose request/response behavior is described in the endpoint tables. Every example uses the common envelope in Section 9. A `204` response has no JSON body.

**GET `/api/v1/organization-memberships`**

```json
{"data":[{"membershipId":"bbbbbbbb-bbbb-4bbb-8bbb-bbbbbbbbbbbb","identityPrincipalId":"11111111-1111-4111-8111-111111111111","displayName":"Demo Employee","roles":["employee"]}],"meta":{"correlationId":"c0a80123-4567-489a-9abc-123456789abc","page":{"limit":20,"nextCursor":null}}}
```

**GET `/api/v1/organization-memberships/{membershipId}`**

```json
{"data":{"membershipId":"bbbbbbbb-bbbb-4bbb-8bbb-bbbbbbbbbbbb","identityPrincipalId":"11111111-1111-4111-8111-111111111111","displayName":"Demo Employee","roles":["employee"]},"meta":{"correlationId":"c0a80123-4567-489a-9abc-123456789abc"}}
```

**GET `/api/v1/support-requests`**

```json
{"data":[{"requestId":"22222222-2222-4222-8222-222222222222","title":"VPN connection issue","outcomeStatus":"answered","createdAt":"2026-11-13T07:55:00Z"}],"meta":{"correlationId":"c0a80123-4567-489a-9abc-123456789abc","page":{"limit":20,"nextCursor":null}}}
```

**GET `/api/v1/support-requests/{requestId}`**

```json
{"data":{"requestId":"22222222-2222-4222-8222-222222222222","title":"VPN connection issue","description":"The VPN client disconnects shortly after connecting.","outcomeStatus":"answered","createdAt":"2026-11-13T07:55:00Z","updatedAt":"2026-11-13T08:00:00Z"},"meta":{"correlationId":"c0a80123-4567-489a-9abc-123456789abc"}}
```

**GET `/api/v1/support-requests/{requestId}/messages`**

```json
{"data":[{"messageId":"33333333-3333-4333-8333-333333333333","messageKind":"response","body":"The request may relate to an unstable network connection.","createdAt":"2026-11-13T08:00:00Z"}],"meta":{"correlationId":"c0a80123-4567-489a-9abc-123456789abc","page":{"limit":20,"nextCursor":null}}}
```

**GET `/api/v1/agent-runs/{agentRunId}`**

```json
{"data":{"agentRunId":"44444444-4444-4444-8444-444444444444","requestId":"22222222-2222-4222-8222-222222222222","status":"completed","completedAt":"2026-11-13T08:00:00Z","recommendation":{"summary":"The request may relate to an unstable network connection.","facts":[],"suggestions":[],"uncertainty":"Root cause not verified."},"policyDecision":null,"humanDecision":null,"toolResult":null},"meta":{"correlationId":"c0a80123-4567-489a-9abc-123456789abc"}}
```

**GET `/api/v1/agent-runs/{agentRunId}/events`**

```json
{"data":[{"eventId":"88888888-8888-4888-8888-888888888888","eventType":"workflow.completed","outcome":"completed","occurredAt":"2026-11-13T08:00:00Z"}],"meta":{"correlationId":"c0a80123-4567-489a-9abc-123456789abc","page":{"limit":20,"nextCursor":null}}}
```

**GET `/api/v1/knowledge/documents`**

```json
{"data":[{"documentId":"99999999-9999-4999-8999-999999999999","title":"VPN troubleshooting guide","status":"active","sourceReference":"demo://knowledge/vpn-guide"}],"meta":{"correlationId":"c0a80123-4567-489a-9abc-123456789abc","page":{"limit":20,"nextCursor":null}}}
```

**GET `/api/v1/knowledge/documents/{documentId}`**

```json
{"data":{"documentId":"99999999-9999-4999-8999-999999999999","title":"VPN troubleshooting guide","status":"active","sourceReference":"demo://knowledge/vpn-guide"},"meta":{"correlationId":"c0a80123-4567-489a-9abc-123456789abc"}}
```

**GET `/api/v1/approvals`**

```json
{"data":[{"approvalId":"55555555-5555-4555-8555-555555555555","requestId":"22222222-2222-4222-8222-222222222222","decisionStatus":"pending","toolKey":"mock_access_request","simulated":true,"requestedAt":"2026-11-13T08:05:00Z"}],"meta":{"correlationId":"c0a80123-4567-489a-9abc-123456789abc","page":{"limit":20,"nextCursor":null}}}
```

**GET `/api/v1/approvals/{approvalId}`**

```json
{"data":{"approvalId":"55555555-5555-4555-8555-555555555555","requestId":"22222222-2222-4222-8222-222222222222","decisionStatus":"pending","proposedAction":{"toolKey":"mock_access_request","parameters":{"requestType":"demo"},"expectedEffect":"Record a simulated request only"},"simulated":true,"expiresAt":"2026-11-13T08:20:00Z"},"meta":{"correlationId":"c0a80123-4567-489a-9abc-123456789abc"}}
```

**POST `/api/v1/approvals/{approvalId}/reject`**

```json
{"data":{"approvalId":"55555555-5555-4555-8555-555555555555","decision":"rejected","decidedAt":"2026-11-13T08:10:00Z","executionStatus":"prohibited"},"meta":{"correlationId":"c0a80123-4567-489a-9abc-123456789abc"}}
```

**GET `/api/v1/tools`**

```json
{"data":[{"toolKey":"mock_access_request","description":"Prepare a demonstration-only access request result.","simulated":true,"approvalRequired":true}],"meta":{"correlationId":"c0a80123-4567-489a-9abc-123456789abc"}}
```

**GET `/api/v1/tool-executions/{executionId}`**

```json
{"data":{"executionId":"66666666-6666-4666-8666-666666666666","approvalId":"55555555-5555-4555-8555-555555555555","status":"succeeded","simulated":true,"result":{"summary":"Simulation completed; no external system was changed."},"completedAt":"2026-11-13T08:12:00Z"},"meta":{"correlationId":"c0a80123-4567-489a-9abc-123456789abc"}}
```

**GET `/api/v1/audit-events`**

```json
{"data":[{"auditEventId":"77777777-7777-4777-8777-777777777777","actorKind":"MEMBERSHIP","actorMembershipId":"99999999-9999-4999-8999-999999999999","actorIdentityPrincipalId":null,"actorServiceKey":null,"eventType":"approval.approved","outcome":"success","correlationId":"c0a80123-4567-489a-9abc-123456789abc","occurredAt":"2026-11-13T08:10:00Z","metadata":"{\"status\":\"APPROVED\"}","requestId":"22222222-2222-4222-8222-222222222222","agentRunId":null,"agentDefinitionId":null,"configVersion":null,"resourceIdentityPrincipalId":null,"membershipRoleId":null,"rolePermissionId":null,"documentId":null,"chunkId":null,"documentRoleGrantId":null,"documentUserGrantId":null,"toolDefinitionId":null,"policyVersion":null,"approvalId":"55555555-5555-4555-8555-555555555555","executionId":null,"executionAttemptNumber":null}],"meta":{"correlationId":"c0a80123-4567-489a-9abc-123456789abc","page":{"limit":20,"nextCursor":null}}}
```

**GET `/api/v1/audit-events/{eventId}`**

```json
{"data":{"auditEventId":"77777777-7777-4777-8777-777777777777","actorKind":"MEMBERSHIP","actorMembershipId":"99999999-9999-4999-8999-999999999999","actorIdentityPrincipalId":null,"actorServiceKey":null,"eventType":"approval.approved","outcome":"success","correlationId":"c0a80123-4567-489a-9abc-123456789abc","occurredAt":"2026-11-13T08:10:00Z","metadata":"{\"status\":\"APPROVED\"}","requestId":"22222222-2222-4222-8222-222222222222","agentRunId":null,"agentDefinitionId":null,"configVersion":null,"resourceIdentityPrincipalId":null,"membershipRoleId":null,"rolePermissionId":null,"documentId":null,"chunkId":null,"documentRoleGrantId":null,"documentUserGrantId":null,"toolDefinitionId":null,"policyVersion":null,"approvalId":"55555555-5555-4555-8555-555555555555","executionId":null,"executionAttemptNumber":null},"meta":{"correlationId":"c0a80123-4567-489a-9abc-123456789abc"}}
```

**GET `/api/v1/reports/operations`**

```json
{"data":{"period":{"from":"2026-11-01T00:00:00Z","to":"2026-11-13T23:59:59Z"},"environment":"prototype-evaluation","ticketOutcomes":{"answered":12,"escalated":3,"awaitingApproval":2,"rejected":1,"failed":1},"latency":{"p50Ms":1800,"p95Ms":6200}},"meta":{"correlationId":"c0a80123-4567-489a-9abc-123456789abc"}}
```

The analytics example is illustrative only; any reported metric requires a documented cohort and measurement method and is not a production SLA or guaranteed business outcome.

## 31. Open API Decisions

1. OIDC provider selection/configuration, deployment callback and TLS topology, secret rotation, MFA expectations, session operations, and role/permission administration. Context selection is implemented through server-validated memberships; a client-controlled organization ID is not an authorization mechanism.
2. Remote public/internal hostnames, HTTPS termination, gateway/routing, private networking, service-token rotation, and operational transport protection. The internal bearer-token contract and Java caller are implemented; HTTP is restricted to loopback and optional HTTPS trust-certificate configuration is available.
3. Exact endpoint naming/versioning approval, content negotiation, ETag/conditional update strategy, and correlation-ID format.
4. Asynchronous execution, background recovery, public lifecycle-event access, and message-broker/callback patterns. Durable synchronous AgentRun/result persistence, status lookup, bounded retry, and request-triggered stale-run recovery are implemented; no callback endpoint or message broker is defined.
5. The initial/processing support request and agent status vocabulary is implemented. Further status transitions for approval/tool workflows remain unselected.
6. Exact request/response schema versions, field-size limits, pagination cursor implementation, and error-code catalog.
7. Rate-limit quotas, request-size limits, idempotency-key retention, and timeout overrides. Defaults are bounded within the SRS 10-second answer-path target; consolidated end-to-end measurement remains pending.
8. LLM model selection and provider data terms. The optional OpenAI adapter is configured only through private environment/secrets; no provider-specific public fields are exposed, and non-synthetic organizational data requires review.
9. Whether optional organization-level knowledge/role/action administration and `ResponseFeedback` are enabled. `ResponseFeedback` remains MVP-Should; binary upload/bulk ingestion is not defined.
10. Tool execution response mode (synchronous `200` or asynchronous `202`) and recovery for ambiguous simulation outcomes.
11. Exact RBAC role names, permission grants, audit read/review policy, privacy thresholds, and external observability integration. Selected tenant audit reads and lifecycle writes exist; membership/RBAC mutation audit paths and a platform audit-read API do not.
12. Retention and deletion policies for API records and provider-bound content, to be resolved before real employee data is processed.

Decisions must remain consistent with the approved PRD, SRS, threat model, architecture, sequence diagrams, and database model. None may create a direct AI authorization path, remove required human approval, or introduce live integrations into the MVP.

## 32. Milestone 11 Implemented Endpoint Inventory

The following additive endpoints are implemented in the current Java controllers. They use the common `{data, meta}` envelope; paginated endpoints return `meta.page.limit` and `meta.page.nextCursor`. Query `limit` is 1–100 (default 20) and cursors are opaque. All tenant scope is resolved from the authenticated server-side organization context. Effective permissions only guide presentation; every operation remains independently authorized by Java.

| Method and path | Request / response | Authorization and data boundary |
|---|---|---|
| `GET /api/v1/permissions` | No body. Returns `{organizationId, membershipId, permissions: string[]}`. | Active server-resolved context; returns only effective permission codes for that membership in the selected organization. |
| `GET /api/v1/organization-memberships?limit=&cursor=` | No body. Returns a page of `{membershipId, status: "ACTIVE", activatedAt}`. | Requires organization-scoped support-request read and assignment permissions. Includes active memberships only; omits principal/provider identifiers and contact details. |
| `GET /api/v1/support-requests/{requestId}/analysis-results?limit=&cursor=` | No body. Returns persisted `AgentRunOutcome` records, including run/configuration IDs, outcome, response-message ID, and timestamps. | Requires request visibility. Results come from persisted completed runs; citation metadata is rechecked against current document/chunk visibility and only persisted message-source links are eligible. This is not a new analysis invocation. |
| `GET /api/v1/knowledge/documents/{documentId}/user-grants?limit=&cursor=` | No body. Returns a page of grant summaries with grant type, target ID/status, grant status, and grant/revocation actor/timestamps. | Requires `knowledge:access:manage`; document and grant are scoped to the current organization. |
| `GET /api/v1/knowledge/documents/{documentId}/role-grants?limit=&cursor=` | Same grant-summary shape. | Requires `knowledge:access:manage`; role and document are scoped to the current organization. |
| `GET /api/v1/tool-executions?limit=&cursor=` | No body. Returns execution summaries with safe simulation result, request/run/configuration, tool/policy version, executing membership, and correlation ID. | Requires `approvals:read` and organization-wide support-request read. Does not expose raw tool arguments or internal failure details. |

These endpoints introduce no new database entities or schema requirements. Proposed migrations V1–V6 remain unapplied; no V7 migration is proposed for this milestone. The remaining contracts in this document include planned/illustrative operations (notably general reporting and public audit-event reads) and must not be interpreted as implemented solely because a section describes them.
