# Enterprise API

The authoritative Java business API for the Autonomous Enterprise AI System. It is the intended boundary for business policy and authorization; AI-generated content is not authorization, and the Python AI service must not execute business tools or bypass this API.

The application provides Spring Security, optional provider-agnostic OIDC login, server-side browser sessions, CSRF protection, membership-based organization context selection, tenant-scoped RBAC authorization, tenant-safe support request/messaging APIs, permission-filtered knowledge access, synchronous bounded AI analysis, durable agent-run persistence, human approvals, simulated tools, and tenant-scoped audit reads. OIDC login resolves a verified issuer/subject pair to the global identity model and may provision a global principal plus external identity on first login. It does not create memberships or grant roles. No tenant roles or role grants are seeded; permission catalog and tool policy data remain proposed in unapplied migrations. Membership/RBAC administration APIs and platform audit reads are not implemented.

## Technology

- Java 25
- Spring Boot 4.1.2
- Maven Wrapper (Maven 3.10.0 distribution)
- MariaDB Connector/J 3.5.10 for the primary database
- Spring Security OAuth2 Client for OIDC authorization-code login
- H2, test scope only, for isolated tests

Spring Initializr generated the Maven project and wrapper with the selected Spring Boot 4.1.2 dependency identifiers.

## Prerequisites

- JDK 25; ensure `JAVA_HOME` and `PATH` select the JDK 25 installation.
- MariaDB 10.11.16 is the selected target; the current XAMPP server version was not re-verified in this task.
- The previously reported `autonomous_enterprise_ai` database and least-privilege runtime account; neither was re-verified in this task.

The setup document records a previously verified local connection, but this task did not re-verify the current XAMPP server or database. See the [database setup reference](../../docs/architecture/DATABASE_SETUP.md) for verification status and configuration.

## Configure database environment variables

`application.yml` reads `DB_URL`, `DB_USERNAME`, and `DB_PASSWORD`. Set them in the same PowerShell session that starts Spring Boot. Load the existing locally managed `DB_APP_PASSWORD` into that session without printing it:

```powershell
$env:DB_URL = "jdbc:mariadb://localhost:3306/autonomous_enterprise_ai"
$env:DB_USERNAME = "aea_app"
$env:DB_PASSWORD = $env:DB_APP_PASSWORD
```

`DB_APP_PASSWORD` is generated and managed locally. Never commit, print, or share it. Generate it only when provisioning or rotating the database account; do not generate a different value on every app launch. The application consumes it as `DB_PASSWORD`. Start the application from that same session:

```powershell
.\mvnw.cmd spring-boot:run
```

[`.env.example`](./.env.example) contains placeholders only. Spring Boot does not load `.env` files automatically; do not commit a real `.env` file or put credentials in source control. DML-only runtime privileges were previously reported but were not re-verified in this task. JPA uses `ddl-auto: none`; the application cannot create or modify the schema. Keep DDL/migrations separate from the runtime identity; details are in the [database setup reference](../../docs/architecture/DATABASE_SETUP.md).

## Configure OIDC login

OIDC is disabled by default. To enable it, configure a trusted provider and register this exact callback URI with that provider:

```text
http://localhost:8080/login/oauth2/code/enterprise-oidc
```

Provide settings through the environment; the client secret must come from a local secret store and must never be printed or committed:

```powershell
$env:OIDC_ENABLED = "true"
$env:OIDC_ISSUER_URI = "https://identity-provider.example"
$env:OIDC_CLIENT_ID = "your-client-id"
$env:OIDC_CLIENT_SECRET = $env:OIDC_CLIENT_SECRET_LOCAL
```

The issuer must be an exact HTTPS issuer URL that supports standard OIDC discovery. Spring Security validates the OIDC response, including issuer and subject. Login starts at `/oauth2/authorization/enterprise-oidc`; successful login redirects to `GET /api/v1/auth/session`, which returns only the global `identityPrincipalId`. `GET /api/v1/auth/csrf` provides a CSRF token for browser requests, and `POST /api/v1/auth/logout` ends the current session and requires that token. `GET /api/v1/auth/login-failed` is a generic failure destination; it does not reveal provider or account details. Provider or identity-store outages return a generic 503 response.

The OIDC callback authenticates an identity, not a tenant membership. A first login may create only an active global `IdentityPrincipal` and its exact `ExternalIdentity`; an unlinked identity or disabled principal is rejected. Email is not used to resolve accounts. `GET /api/v1/auth/organization-context/options` returns the caller's eligible memberships. `PUT /api/v1/auth/organization-context` selects by membership ID only after the server verifies its ownership and active lifecycle; organization IDs from request data or headers are never accepted as selection authority. The selected membership is held in the server-side session and revalidated for each organization authorization decision. No membership, role, permission, or role mapping is automatically granted. Configure `SESSION_COOKIE_SECURE=false` only for local HTTP development; secure cookies are on by default, with HttpOnly, SameSite=Lax, session fixation protection, and a 30-minute default session timeout. See [Authentication and Identity Architecture](../../docs/architecture/AUTHENTICATION_AND_IDENTITY.md).

## Configure internal AI analysis

The internal AI client is disabled by default. To enable it, configure `AI_SERVICE_ENABLED=true`, the `AI_SERVICE_URL`, and a high-entropy `AI_SERVICE_TOKEN` (minimum 32 characters) identical to the Python service token. HTTP is accepted only for loopback; a remote AI service URL must use HTTPS. Restrict service networking and manage/rotate the shared token through deployment secrets. The Java client defaults to 1-second connection and 9-second read timeouts (combined configuration capped at 10 seconds) and retries at most once only after a connection refusal; it does not retry timeouts or HTTP responses. The bearer token is never returned to browser clients.

The public `POST /api/v1/support-requests/{requestId}/analysis` operation additionally requires `support-requests:analysis:create`, applicable request-read permission, and `knowledge:retrieve`. Spring Boot uses the server-resolved membership to retrieve eligible knowledge and sends only those chunks to Python. See [AI service setup](../../ai-service/README.md) for provider configuration.

Additional tenant-scoped read APIs are available for the frontend: `GET /api/v1/permissions` returns effective permission codes for presentation; `GET /api/v1/organization-memberships` returns an authorized page of active membership IDs; `GET /api/v1/support-requests/{requestId}/analysis-results` returns persisted analysis outcomes with citations revalidated against current visibility; knowledge document `/user-grants` and `/role-grants` routes return paginated grant history; and `GET /api/v1/tool-executions` returns paginated safe simulation history. Each request is still authorized by Java; permission discovery is never an authorization token. See [API Contracts](../../docs/api/API_CONTRACTS.md) and [Frontend Integration](../../docs/architecture/FRONTEND_INTEGRATION.md) for boundaries and permissions.

For remote AI service connections, optionally set `AI_SERVICE_TRUST_CERT` to a PEM CA certificate and use an HTTPS `AI_SERVICE_URL`. Normal hostname and certificate validation stays enabled; do not use this option to bypass validation. The Compose evaluation package mounts the CA and configures the Python service certificate/key, but certificate provisioning and the TLS handshake have not been verified. See the [deployment guide](../../deployment/DEPLOYMENT_GUIDE.md).

## Maven Wrapper (Windows PowerShell)

From `backend/enterprise-api`:

```powershell
$env:JAVA_HOME = "C:\Path\To\jdk-25"
$env:Path = "$env:JAVA_HOME\bin;$env:Path"
.\mvnw.cmd -version
.\mvnw.cmd clean verify
```

The wrapper downloads its pinned Maven distribution on first use; a separate Maven installation is not required.

## Run tests

```powershell
.\mvnw.cmd test
```

Repository tests use an isolated in-memory H2 schema and do not connect to MariaDB. MariaDB integration tests are disabled unless explicitly enabled with test-specific connection settings; they were not run as part of this task.

## Start the application

Set the database environment variables above in this PowerShell session, ensure the MariaDB service is running, and run:

```powershell
.\mvnw.cmd spring-boot:run
```

The Actuator health endpoint is `http://localhost:8080/actuator/health`; readiness and liveness groups are also configured. A successful local startup and health check were previously reported, but were not re-verified in this task. Only health endpoints are exposed; health details and components are not exposed.

## Current limitations

- OIDC identity authentication is an optional foundation. Tenant selection and support request/messaging endpoints are implemented; configured RBAC permission grants are required and default-deny.
- OIDC provider credentials and metadata are deployment configuration, and no provider is selected or configured by default. Session/cookie behavior must be deployed behind HTTPS; the local HTTP exception must not be used in shared environments.
- `POST /api/v1/support-requests/{requestId}/analysis` requires `support-requests:analysis:create`, applicable request-read permission, and `knowledge:retrieve`. It passes only Java-authorized retrieval results to FastAPI. Configure `AI_SERVICE_ENABLED`, `AI_SERVICE_URL`, and a high-entropy `AI_SERVICE_TOKEN` matching the FastAPI environment. The internal call is disabled by default; deployment must protect the private network and TLS.
- OpenAI is an optional concrete provider adapter in FastAPI, disabled unless configured there with `LLM_PROVIDER=openai`, `LLM_MODEL`, and `LLM_API_KEY`. Provider terms/data handling and approval remain open before real organizational data is processed.
- Analysis is synchronous. AgentRun lifecycle, structured results, verified citations, and AI messages are persisted by the application code; the run ID is not merely a correlation identifier. Proposed human approvals and simulated tool execution are application-backed, but no live enterprise action is available. There is no external ticket integration, embedding provider, or long-term vector search.
- Proposed V1–V6 migrations exist at `src/main/resources/db/migration` but none was applied; the current database schema state is unverified. Hibernate schema creation and updates are disabled. Milestone 11 adds no schema change and proposes no V7 migration.
- Flyway is configured only as an explicitly invoked Maven plugin; it is absent from application runtime dependencies and does not run at application startup. Migration account provisioning and privileges remain unverified.
- The Knowledge Agent's long-term retrieval technology remains undecided; the current phrase-search implementation is a replaceable relational baseline, not vector or semantic search.
- MariaDB credentials must be supplied locally. No real credentials are included here.
- Optional Docker Compose packaging is for controlled evaluation only. The Compose DB initialization restricts its runtime account to DML, but no Flyway migration is run and an initialized compatible schema is required; images, TLS, health behavior, egress, and recovery remain unverified. It does not replace XAMPP as the local setup.
