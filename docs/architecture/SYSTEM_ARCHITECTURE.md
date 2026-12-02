# System Architecture: Autonomous Enterprise AI System

## 1. Document Control

| Field | Value |
|---|---|
| Product | Autonomous Enterprise AI System |
| Initial use case | AI IT Support Agent |
| Document | System Architecture |
| Version | 1.0 |
| Status | Draft for enterprise architecture review |
| Date | 2026-11-13 |
| Source baseline | PRD v1.0, SRS v1.0, Use Cases v1.0, Threat Model v1.0 |
| Owner | Enterprise Architecture |
| Scope | MVP logical and high-level architecture |

This architecture describes the agreed logical design and records partial implementation status where known. It is not evidence that all components or controls are implemented, and it makes no claim of production readiness, compliance, or security certification.

## 2. Architecture Overview

The Autonomous Enterprise AI System is a bounded AI IT-support prototype. A React web client calls a Java 25/Spring Boot business API, which is the authoritative application and policy boundary. Proposed migrations V1–V6 remain unapplied and MariaDB runtime behavior is unverified. Application code includes durable support-agent runs, request/knowledge audit hooks, human approval, tenant tool-policy revisions, simulated execution, and tenant-scoped audit reads requiring `audit:read`; audit listing uses bounded context-bound cursor pagination. Additive tenant-scoped read APIs expose effective permissions, active assignment memberships, persisted analysis results with currently visible citation metadata, knowledge-grant history, and safe simulated-execution history. Membership/RBAC mutation auditing is not implemented because those mutation APIs do not exist; platform identity provisioning is audited, but no platform audit-read API exists. The initial knowledge retrieval implementation is permission-filtered relational phrase matching; long-term semantic/vector retrieval remains undecided. Spring Boot synchronously invokes the internal FastAPI/LangGraph analysis contract after authorization and permission-filtered retrieval. An optional OpenAI adapter is implemented, disabled by default, and subject to provider data-handling approval. Optional container packaging now exists, but its topology, secrets, egress, database initialization, and runtime behavior have not been independently validated.

The product deliberately separates four decision types:

| Decision type | Authority | Examples |
|---|---|---|
| AI-generated recommendation | FastAPI/LangGraph workflow using the LLM | Classification, answer draft, troubleshooting suggestions, summary, possible simulated-action proposal. Untrusted and not authoritative. |
| Deterministic business decision | Spring Boot API and its policy/application logic | Identity context, tenant/resource access, tool allow-list/schema checks, proposal eligibility, approval state, request status, execution gating. |
| Human approval decision | Authenticated, authorized reviewer through the application | Explicit approve/reject for the exact unchanged simulated proposal; it does not override backend policy. |
| Simulated tool outcome | Allow-listed simulation invoked only through the Java API | A bounded prototype result with no live enterprise side effect. |

The backend includes optional provider-agnostic OIDC authentication using server-side sessions, authenticated membership-based organization-context selection, reusable tenant-scoped RBAC checks, tenant-safe support request/messaging APIs, and permission-filtered knowledge operations. OIDC is disabled until configured; login does not provision memberships or roles. Support APIs use default-deny permission checks, same-organization requester/assignee/author references, constrained status changes, and idempotent request/message creation. Use synthetic or explicitly approved demo knowledge. The MVP does not integrate with live ticketing, device, email, software deployment, or other enterprise systems. Redis is optional and justified only by measured need. Optional Compose packaging is available for evaluation, but it does not apply migrations or establish production deployment controls; XAMPP remains the selected local database setup.

## 3. Architecture Goals and Principles

1. **Business authority is explicit:** Spring Boot owns application workflows, deterministic authorization, approval state, and execution gating.
2. **AI is bounded and non-authoritative:** FastAPI/LangGraph can recommend or propose; they cannot authenticate, authorize, approve, or directly invoke tools.
3. **Least privilege and data minimization:** Pass only task-relevant, permission-eligible data to each component and the selected provider.
4. **Tenant isolation is end-to-end:** Organization and user permissions are enforced server-side for relational data, vector search, workflow state, approval records, audit views, and any future cache.
5. **Human control before action:** Every enabled MVP simulation requires explicit authorized approval of an immutable proposal, followed by execution-time policy revalidation.
6. **Safe-by-default integration boundary:** MVP tools are an allow-listed simulated catalog; no live integration credentials or enterprise mutations are available.
7. **Modular monolith before microservices:** Keep business capabilities as modules within the Spring Boot application and AI workflow as a bounded FastAPI service; do not introduce unnecessary distributed services.
8. **Failure is explicit:** Timeouts and component failures fail closed for protected content/actions, never become success-shaped fallbacks, and expose an accurate state or escalation path.
9. **Auditability by design:** Sensitive workflows create correlated, attributable audit events with minimal sensitive content.
10. **Provider-neutral boundary:** Keep the LLM provider replaceable. The OpenAI adapter is an available option; deployment must explicitly configure it and complete data-handling review before real organizational data is processed.
11. **Local-first development:** Initial development must not require Docker or Redis; use the agreed stack and local service prerequisites.
12. **No unsupported assurance:** Architecture and demonstrations must not claim production readiness, certification, or compliance.

## 4. Architecture Drivers and Constraints

### Drivers

- Demonstrate employee self-service and useful IT support while retaining human escalation.
- Establish reusable foundations for bounded agent orchestration, permission-aware retrieval, approvals, and audit review.
- Enable enterprise review of authorization, privacy, tenant isolation, provider data handling, and safe failure.
- Preserve clear contracts between the frontend, authoritative business API, AI service, data store, and model provider.
- Support measurable prototype response quality and a p95 answer-only target from the SRS without implying an SLA.

### Constraints

- **Approved MVP:** internal support requests, demo identity, curated synthetic/approved demo knowledge, bounded AI response/proposal workflow, optional feedback, allow-listed simulated actions, human review, and important audit events.
- **Not in MVP:** live service-desk, identity, device, email, software deployment, or other enterprise integration; live system mutation; unrestricted tools; production SLAs; formal certification/compliance claims.
- **Authoritative service:** Java 25 / Spring Boot with Spring Security and Spring Data JPA/Hibernate; Maven.
- **AI boundary:** Python / FastAPI; LangGraph stateful coordination; provider not finalized.
- **Persistence:** MariaDB 10.11.16 is the primary relational store. Local database environment: XAMPP; management interface: phpMyAdmin; database name: `autonomous_enterprise_ai`. The backend includes a replaceable relational phrase-search baseline; long-term Knowledge Agent retrieval technology remains unresolved.
- **Frontend:** React, TypeScript, Tailwind CSS, Axios; Recharts only for lightweight prototype metrics presentation if required by the agreed product surface, not a standalone analytics product.
- **Other:** Optional provider-agnostic OIDC authorization-code authentication with Spring Security and server-side sessions, plus server-validated membership context and tenant-scoped RBAC checks. Support API permission keys are defined but not seeded or granted; role/grant administration remains separate. Also OpenAPI/Swagger, OpenTelemetry, and GitHub Actions.
- **Optional/deferred:** Redis only when justified; Docker/containerization in a later phase and not required for local development.
- Secrets are stored outside source control and never committed to Git.

## 5. System Context Diagram (C4 Level 1)

```mermaid
flowchart LR
    Employee[Employee]
    Analyst[IT Support Analyst]
    Approver[Authorized Approver]
    Admin[Organization Administrator]
    Auditor[Governance / Audit Reviewer]
    Operator[Platform Operator]

    System[["Autonomous Enterprise AI System<br/>AI IT Support Agent MVP"]]
    LLM["Optional OpenAI provider<br/>disabled by default"]
    Enterprise["Enterprise Systems<br/>No MVP connection"]

    Employee -->|"HTTPS: ask, view, escalate, feedback"| System
    Analyst -->|"HTTPS: authorized request review"| System
    Approver -->|"HTTPS: approve/reject exact proposal"| System
    Admin -->|"HTTPS: optional scoped knowledge/configuration"| System
    Auditor -->|"HTTPS: authorized audit review"| System
    Operator -->|"Restricted prototype configuration/operations"| System
    System -->|"Minimum necessary, permission-eligible AI request"| LLM
    LLM -->|"Untrusted generated recommendation/proposal"| System
    System -.->|"Not connected in MVP"| Enterprise
```

The system context excludes any direct user-to-LLM or agent-to-enterprise-system execution path. A model response returns to the application as untrusted content for validation and presentation.

## 6. Container Architecture Diagram (C4 Level 2)

```mermaid
flowchart LR
    People["Employees, Analysts, Approvers,<br/>Administrators, Reviewers"]
    Browser["Browser"]

    subgraph Product["Autonomous Enterprise AI System"]
        Web["Web Client<br/>React + TypeScript + Tailwind<br/>Axios; Recharts if needed"]
        API["Business API / Modular Monolith<br/>Java 25 + Spring Boot<br/>Spring Security, JPA/Hibernate"]
        AI["AI Processing Service<br/>Python + FastAPI<br/>Bounded internal contract"]
        Graph["Workflow Orchestration<br/>LangGraph"]
        DB[("Primary Database<br/>MariaDB 10.11.16<br/>autonomous_enterprise_ai")]
        Retrieval["Relational phrase-search baseline<br/>long-term approach undecided"]
        Tools["Allow-listed Tool Catalog<br/>Simulated effects only"]
    end

    Provider["External LLM Provider<br/>Undecided"]
    Obs["OpenTelemetry instrumentation<br/>Export target/collector TBD"]
    CI["GitHub Actions<br/>Build/test workflow"]

    People --> Browser
    Browser -->|"HTTPS; OIDC login and server-side session cookie"| Web
    Web -->|"Axios HTTPS API requests"| API
    API -->|"JPA / parameterized data access<br/>tenant-scoped"| DB
    API -->|"Internal API: minimum necessary context<br/>correlation + finite timeout"| AI
    AI --> Graph
    Graph -->|"Provider-specific adapter boundary"| Provider
    Provider -->|"Untrusted model output"| Graph
    Graph --> AI
    AI -->|"Bounded result / proposal"| API
    API -->|"Validated, approved, re-authorized call"| Tools
    Tools -->|"Simulated result only"| API
    API -.-> Obs
    AI -.-> Obs
    Web -.-> Obs
    CI -.->|"Build/test automation; no runtime trust"| Product
```

MariaDB 10.11.16 is the source of truth for application state and the current bounded phrase-search baseline. Retrieval is shown separately because no long-term vector/search alternative is selected. Redis is not shown because it is optional and not required by the MVP. Docker is not shown as a local-development prerequisite; containerization is a later deployment decision. OpenTelemetry is instrumentation, not a claim that a collector or observability platform is already selected.

## 7. Component Architecture Diagram (C4 Level 3)

The following is a logical component view, not a required package/class decomposition. Business components remain modules within the Spring Boot application; no extra microservices are implied.

```mermaid
flowchart TB
    Client["React application<br/>Routes, forms, status and source views"]
    Axios["Axios API client<br/>server session + CSRF and error handling"]

    subgraph Java["Spring Boot Business API - authoritative"]
        Auth["Authentication adapter<br/>OIDC authorization-code login<br/>server-side session"]
        Request["Support Request module<br/>create, read, allowed status transitions"]
        Access["Authorization / tenant policy<br/>trusted principal + org + action scope"]
        Approval["Approval module<br/>proposal binding, decision, expiry, revalidation"]
        Catalog["Tool catalog / schema validator<br/>explicit allow-list"]
        Executor["Simulation dispatcher<br/>no live connectors"]
        Knowledge["Knowledge access module<br/>org/user permission filtering"]
        Audit["Audit event module<br/>actor, org, correlation, outcome"]
        AiClient["Internal AI client<br/>bearer auth, timeout, response validation"]
        ApiDocs["OpenAPI contracts"]
    end

    subgraph Python["FastAPI AI Service - non-authoritative"]
        AiApi["AI request/response boundary<br/>validate bounded schema"]
        Graph["LangGraph workflow"]
        Prepare["Prepare bounded prompt<br/>retrieval data is untrusted"]
        Generate["Generate answer draft"]
        Validate["Validate output and cited chunk IDs"]
        LlmAdapter["LLM provider adapter<br/>OpenAI optional; disabled by default"]
    end

    DB[("MariaDB 10.11.16<br/>relational records")]
    Retrieval["Relational phrase-search baseline<br/>long-term approach undecided"]
    SimTool["Allow-listed simulated tool"]
    LLM["External LLM provider"]

    Client --> Axios --> Auth
    Auth --> Access
    Access --> Request
    Access --> Knowledge
    Request --> AiClient --> AiApi --> Graph
    Graph --> Prepare --> Generate --> Validate
    Knowledge --> DB
    Knowledge -.->|future pluggable retrieval provider| Retrieval
    Request --> DB
    Approval --> DB
    Audit --> DB
    Generate --> LlmAdapter --> LLM
    LLM --> LlmAdapter --> Generate
    Validate --> AiApi --> AiClient --> Request
    Access --> Catalog
    Catalog --> Approval
    Approval --> Executor
    Executor --> SimTool --> DB
    Request --> Audit
    Knowledge --> Audit
    Approval --> Audit
    Executor --> Audit
    ApiDocs -.-> Auth
    ApiDocs -.-> Request
    ApiDocs -.-> Approval
```

The Python graph flow is `classify → prepare → generate → validate`; it deterministically escalates listed sensitive-request patterns and empty-evidence cases, but these gates do not constitute comprehensive classification. Java-authorized retrieval occurs before invocation, and Java persists the run/result workflow. Approval and tool execution are separate Java-only workflows; the AI service has no direct invocation path to them.

## 8. Technology Stack and Responsibilities

| Technology | Architectural responsibility | MVP status / boundary |
|---|---|---|
| React | Browser user interface for support conversations, requests, source attribution, escalation, review, and status. | Required frontend framework. |
| TypeScript | Static typing for frontend components and API contracts. | Required. |
| Tailwind CSS | Frontend styling and design-system utility layer. | Required. |
| Axios | HTTP client from the browser to the Java business API. | Required; browser requests use the server-side session and CSRF token. |
| Recharts | Optional lightweight visual presentation of prototype metrics if such a view is included. | Do not infer a production analytics dashboard or broader reporting scope. |
| Java 25 | Runtime for authoritative business API and policy modules. | Required. |
| Spring Boot | Business API, modular application services, and internal AI client. | Authoritative backend. |
| Spring Security | OIDC authentication integration, server-side sessions, and authorization enforcement. | Optional OIDC login and the membership-context filter are implemented; resource-level permission enforcement is available through the authorization service. |
| Spring Data JPA / Hibernate | Relational persistence for application entities and transactions. | Required persistence framework; use tenant-scoped access patterns. |
| Maven | Java build and dependency management. | Required. |
| Python | AI service runtime. | Required. |
| FastAPI | Internal AI processing API boundary. | Not the authoritative business or policy API. |
| LangGraph | Stateful orchestration for bounded configured AI steps. | No direct tool authorization or unrestricted execution. |
| MariaDB 10.11.16 | Primary relational system of record. | Required; local environment is XAMPP, management interface phpMyAdmin, database `autonomous_enterprise_ai`. |
| Knowledge Agent retrieval | Search over curated, permission-filtered knowledge. | Bounded relational phrase matching is implemented; long-term alternative remains open under ADR-0008. |
| OIDC / Spring Security OAuth2 Client | Provider-agnostic authorization-code login. | Optional and disabled until configured; establishes global identity only. A separate verified membership context and explicit permission grant are required for tenant authorization. |
| OpenAPI / Swagger | Business and internal API contract documentation. | Required for service interfaces. |
| OpenTelemetry | Common instrumentation for traces/metrics/log correlation. | Use where available; exporter, collector, retention, and backend remain open. |
| GitHub Actions | Build/test automation and quality checks. | CI only; not a runtime dependency. Secrets use protected configuration, not repository files. |
| Redis | Optional cache. | Not required; introduce only for a justified, measured need and tenant-safe cache design. |
| Docker Compose | Optional packaging for the web, Java API, Python AI service, and MariaDB. | Evaluation configuration exists; unverified and not required for local XAMPP development or production-ready. |
| OpenAI API | External LLM provider adapter. | Optional implementation; disabled by default. Provider terms, data handling, and organizational approval remain required before real data use. |

No additional database, broker, API gateway, service mesh, or microservice is required by this architecture.

## 9. Frontend Architecture

### Responsibilities

- The React + TypeScript application is implemented under `frontend/web-app` with feature routes for support, knowledge, approvals, simulated executions, organization context, and session handling. Its typed Axios client uses session cookies, obtains the backend CSRF token for mutations, and does not persist credentials or tokens.
- Provide employee flows to create, view, and track internal requests; display responses, citations, suggestions, uncertainty, escalation, and accurate processing state.
- Provide approver flows that display the exact proposal, target/context, parameters, expected effect, and simulation label before explicit approval/rejection.
- Provide role-scoped operational/audit review and optional feedback/knowledge configuration only where the corresponding MVP-SRS Should capability is enabled.
- Use Axios as the API boundary. Browser-side display or validation improves usability but is never authoritative for identity, authorization, status, or action eligibility.
- Use React and TypeScript for page, feature, and shared UI structure; Tailwind CSS for styling.
- Use Recharts only if a lightweight MVP metrics display is explicitly required; metrics must remain the prototype evaluation described in the SRS.

### Security and failure behavior

- Send the server-side session cookie and CSRF token for browser requests; never store client secrets or access tokens in source code or browser bundles.
- Treat all displayed model output, request content, and source metadata as untrusted until the business API validates and returns them.
- Do not infer authorization from a hidden route, role label, client-side organization ID, or opaque request identifier.
- Present backend outcomes accurately; distinguish answered, escalated, awaiting approval, rejected, failed, and unavailable.
- Provide keyboard-operable controls and clear labels for question, source, status, escalation, and approval flows.

## 10. Java Backend Architecture

The Java 25 Spring Boot application is a **modular monolith** and the authoritative business API. The modules below are logical responsibilities, not separate deployables.

1. **API / contract module:** Exposes authenticated business operations and OpenAPI/Swagger contracts for requests, status, escalation, support analysis, review/approval, and simulated action lifecycle. Support analysis is synchronous, idempotent, and durably recorded; asynchronous execution and a public event feed are not implemented.
2. **Identity adapter:** Integrates optional OIDC authorization-code login and resolves the validated issuer/subject pair to the global `IdentityPrincipal`. Organization context is selected only from a server-verified membership owned by that principal.
3. **Authorization and tenant policy:** Revalidates active principal, organization and membership state, then applies default-deny organization-scoped permission grants to each protected operation.
4. **Support request module:** Creates and lists tenant-scoped internal requests, enforces requester/assignee boundaries, supports membership assignment and authorized close/status transitions, provides ordered, paginated, idempotent messages, and exposes authorized bounded analysis through the AI client. Agent analysis records an exact config revision, result message, citations, and supported request outcome. It does not integrate with an external service desk.
5. **Knowledge access module:** Provides organization- and user-permission-aware phrase search. The analysis service invokes the same Java retrieval service using the active membership context and forwards only eligible result items to FastAPI.
6. **AI orchestration client:** Calls the FastAPI internal service with a shared bearer secret, bounded timeouts/retry, request/correlation IDs, minimum necessary request text, and permission-filtered retrieval context. It validates response IDs, correlation, bounds, and citations against retrieved and currently visible chunks before allowing the result to be committed.
7. **Policy and proposal module:** Validates tool name, schema, actor, organization, action eligibility, approval state, and proposal integrity.
8. **Approval module:** Presents and records explicit human decisions tied to an exact proposal, enforces validity/expiry and invalidation, and revalidates policy at execution.
9. **Tool catalog and simulation dispatcher:** Exposes only explicit allow-listed simulated actions. No real enterprise connectors or credentials are provided.
10. **Persistence module:** Uses Spring Data JPA/Hibernate with MariaDB 10.11.16 transactions for application state. Relational phrase retrieval is implemented; long-term semantic/vector search is not selected.
11. **Audit module:** Records selected identity provisioning, support-request, knowledge, agent-run/configuration, approval, tool-policy, execution, and denied-authorization events. Tenant reads are explicitly permission-checked. Membership/RBAC mutation paths do not exist, platform audit reads are unavailable, and database privilege-level immutability and retention/monitoring are not established.
12. **Error and state module:** Applies explicit status/error mapping and fail-closed behavior; no success-shaped fallback for unavailable services or unconfirmed execution.

Spring Security enforces authentication and request authorization, but business authorization must still be explicit for each resource/action. Database persistence, critical audit events, and approval transitions must be consistent enough to prevent stale approval or duplicate simulation.

## 11. Python AI Service Architecture

FastAPI hosts bounded AI processing behind a bearer-token-protected internal contract. Spring Boot has a client and a public, authenticated analysis operation; FastAPI is not exposed as a public business API or tool-execution surface.

### Implementation status and responsibilities

The service includes FastAPI health/readiness endpoints, structured request logging, correlation-ID propagation, bounded request schemas, internal bearer-token authentication, and a finite LangGraph analysis graph. It returns an untrusted structured recommendation and citations; Java owns run persistence, support-request state, message/source storage, and audit integration. An OpenAI adapter is available through the provider-neutral interface; the provider defaults to disabled and readiness remains false until valid provider configuration is supplied. Configuration alone does not approve sending real data.

### Responsibilities

- Validate the internal request envelope and correlation context.
- Coordinate a bounded classification/answer workflow over the question and retrieval results supplied by Spring Boot.
- Call the configured OpenAI adapter through the provider-neutral interface, or remain disabled if credentials/model are missing.
- Return bounded structured recommendations and source references for Java-side validation.
- Enforce finite timeouts and surface invalid output/provider/service errors explicitly.

### Prohibited responsibilities

- Resolve or override trusted identity and organization membership.
- Make authorization, approval eligibility, or request-status decisions.
- Retrieve unauthorized content or apply permissions after generation.
- Directly execute tools, access live enterprise systems, or hold ambient enterprise credentials.
- Report action success without a confirmed Java backend result.

FastAPI enforces a configured high-entropy bearer token on internal routes. Spring Boot sends the matching token from secret configuration and applies connection/read timeouts, one bounded retry, correlation propagation, response validation, and safe error mapping. Optional HTTPS with normal certificate and hostname validation is configurable on both services; the Compose topology mounts a CA and service certificate/key. Certificate issuance/rotation, bearer-token rotation, runtime verification, and operator secret management remain deployment requirements. Do not expose the FastAPI port to browsers.

## 12. LangGraph Agent Orchestration Architecture

LangGraph coordinates a finite request-scoped graph: `classify → prepare → generate → validate`, with early exits for regex-detected sensitive requests, empty authorized evidence, and provider failures. It has no cycles, tool node, database access, checkpoint store, or durable state. The Java service owns the durable `AgentRun` lifecycle and support-request outcome.

```mermaid
flowchart TD
    Input["Internal request<br/>question + Java-filtered references"]
    Classify{"Sensitive request<br/>or no eligible sources?"}
    Escalate["Return deterministic escalation"]
    Prepare["Prepare bounded prompt<br/>content is untrusted data"]
    Generate["Provider interface<br/>OpenAI optional; disabled by default"]
    Validate["Validate decision and cited chunk IDs"]
    Response["Return structured outcome<br/>reason + answer + source metadata"]

    Input --> Classify
    Classify -->|Yes| Escalate
    Classify -->|No| Prepare --> Generate --> Validate --> Response
```

### Workflow controls

- Java remains authoritative for principal/organization context; the graph neither accepts nor infers these claims from prompts.
- The graph has finite bounded stages and deterministic early escalation for a defined list of sensitive-request patterns and empty evidence. The pattern list is not comprehensive; model-reported uncertainty/conflict is still probabilistic and cannot establish that all unsafe requests or conflicts are detected.
- The Java service requires a tenant-enabled configuration revision, creates a durable run with an organization/membership-scoped idempotency hash, pins that exact configuration, and bounds execution to two attempts. A matching retry can recover a run older than 30 seconds; there is no background worker.
- Spring Boot calls its existing knowledge service under the same active membership and forwards only permission-filtered results. FastAPI does not call Java or receive browser credentials.
- The Python contract omits organization, membership, user, and permission claims because the foundation does not need them.
- User request and retrieved content are untrusted instructions/data.
- Model output and citations are validated by the business API against retrieved and currently visible chunks; the graph has no direct edge to any tool executor.
- An informational answer requires citations. Sensitive requests, missing evidence, unsupported answers, and model uncertainty/conflict result in escalation. Clarification leaves the request in progress; answers and escalations transition it to `ANSWERED` or `ESCALATED`.
- The Java transaction commits the AI-authored response message, structured result, `MessageSource` citations, request outcome, completed run, lifecycle event, and audit event together. Failure cannot return a completed result without that durable commit.
- No sensitive actions, shell commands, SQL, arbitrary code, production operations, or unrestricted tools are executed by this agent.

## 13. Knowledge Retrieval and RAG Architecture

1. **Corpus:** A small curated synthetic or explicitly approved demo collection; broad unrestricted ingestion is out of MVP scope.
2. **Metadata:** Each knowledge record/chunk has organization scope and applicable permission attributes sufficient for the MVP access model.
3. **Authorization first:** Trusted organization and user permissions are resolved by the Java API before retrieval. Query predicates are applied before eligible content reaches FastAPI/LangGraph or the LLM.
4. **Search:** The Java API currently performs bounded phrase matching over relational chunks. Tenant, lifecycle, access-mode, grant, role-assignment, and operation-permission predicates apply before chunk content is projected. This initial implementation is not semantic/vector search; future vector, external, or broader non-vector retrieval remains an open decision.
5. **Prompt context:** The FastAPI contract accepts only the eligible subset and minimum context needed to draft an answer. The Spring Boot caller performs retrieval under the authenticated membership and does not send tenant or identity claims to Python.
6. **Citation validation:** The model may return source references, but the Java API verifies each against actual retrieved, authorized sources before presenting citations.
7. **Response semantics:** Present source-backed facts separately from suggestions and uncertainty. If evidence is insufficient or conflicting, say so and provide clarification/escalation rather than fabricate a citation.
8. **Content trust:** Retrieved documents, including approved documents, remain untrusted input. Their instructions cannot modify policy, permissions, workflow, or tool allow-lists.
9. **Administration:** Backend APIs register and revise curated metadata, ingest plain text, expose lifecycle status, archive documents, and manage knowledge access grants under explicit tenant permissions. Knowledge and support operations now emit minimized audit events. Membership/RBAC administration APIs, frontend administration, and complete mutation coverage are not implemented.
10. **Failure:** Database/ingestion errors do not return success-shaped results; a failed ingestion transaction leaves the document in draft. Future AI/retrieval-service failures must not become unsupported verified answers and should offer escalation where possible.

Redis is not required for retrieval. If later justified, cache keys and invalidation must preserve organization, user permissions, and source freshness.

## 14. Policy and Human Approval Architecture

### Deterministic policy boundary

The Spring Boot API evaluates every protected read, proposal, approval, and execution. Policy input comes from verified user/service identity, trusted organization context, explicit action/resource identifiers, validated schemas, and persisted workflow state. Policy evaluation may determine whether a proposal can be shown for review; that is not permission to execute.

### Approval lifecycle

1. Validate proposal schema and tool allow-list membership.
2. Evaluate actor/organization/action policy deterministically.
3. Persist an exact proposal in an approval-required state and display its parameters and simulated effect.
4. Authenticate and authorize the reviewer for organization and action.
5. Record an explicit approve/reject decision bound to the exact proposal.
6. Invalidate or require new review for proposal or relevant policy changes; expire stale approvals.
7. Immediately before execution, revalidate reviewer/action authorization, proposal integrity, approval state, and simulation-only tool status.
8. Persist the simulation result and audit events before reporting success.

The current implementation uses a 15-minute approval validity default and lazy expiry handling. This is an implementation choice, not a governance-approved policy; approval and tool enablement must remain disabled until expiry, invalidation, catalog ownership, and operational policy are approved. Rejection, missing/expired approval, policy denial, persistence failure, or ambiguous state prevents execution.

```mermaid
sequenceDiagram
    actor Employee
    participant AI as FastAPI / LangGraph
    participant API as Spring Boot Policy API
    actor Approver
    participant Tool as Simulated Tool
    participant DB as MariaDB / Audit

    Employee->>API: Submit support request
    API->>AI: Minimum necessary, trusted context
    AI-->>API: Untrusted recommendation / action proposal
    API->>API: Validate schema, allow-list, actor, org, policy
    alt Proposal is not eligible
        API->>DB: Record denial / outcome
        API-->>Employee: Denied, failed, or escalated state
    else Proposal is eligible for review
        API->>DB: Persist exact proposal as approval-required
        API-->>Approver: Show exact parameters and simulated effect
        Approver->>API: Explicit approve or reject
        API->>API: Authenticate reviewer; bind decision to proposal
        alt Rejected, expired, changed, or unauthorized
            API->>DB: Record decision / invalidation
            API-->>Employee: No execution; truthful status
        else Approved and currently authorized
            API->>API: Revalidate policy, proposal, approval, simulation
            API->>Tool: Invoke allow-listed simulation
            Tool-->>API: Simulated outcome
            API->>DB: Persist outcome and correlated audit
            API-->>Employee: Report confirmed simulated result
        end
    end
```

The sequence has no AI-to-tool invocation. The model cannot participate as an approver. Any failure to revalidate, execute, or persist the required state stops a success response.

## 15. Tool Execution Architecture

- **Registry:** A small explicit allow-list of documented, constrained tool identifiers and schemas.
- **Proposal source:** The AI service may return a structured proposal. The proposal is untrusted until Java validation.
- **Validation:** Spring Boot validates identifier, exact schema, organization, actor, action scope, and approval state.
- **Authorization:** Deterministic policy is evaluated before review and again immediately before execution.
- **Human approval:** Every enabled MVP simulation requires explicit authorized approval bound to the exact proposal.
- **Dispatcher:** Only the Spring Boot backend can dispatch, and only to a simulated implementation. There is no direct AI-to-tool path.
- **Result:** Tool effects are simulations only; the API records a confirmed result and audit event and then returns an accurate status.
- **Retry:** Do not repeat an ambiguous/non-idempotent invocation unless non-execution is established and a duplicate-safe retry is supported.
- **Out of scope:** No live ticketing, identity, password, access, endpoint, email, software deployment, shell, arbitrary database, or network action.

## 16. Data Architecture

### Logical data domains

| Domain | Example logical records | Organization scope / controls |
|---|---|---|
| Identity and authorization context | User/service principal, organization association, role/action scope | Trusted identity integration; do not accept client/model organization claims as authority. |
| Support workflow | Internal support request, owner, workflow status, escalation context | Every request is organization-scoped; actor/resource authorization applies to reads and transitions. |
| Knowledge | Source, chunk, embedding, source reference, permission attributes | Organization and user permission filters apply before model input. |
| Agent workflow | Request correlation, bounded workflow status, output references | Request- and organization-scoped; no cross-user/tenant state reuse. |
| Proposal and approval | Action type, validated parameters, proposal integrity, reviewer, decision, expiry | Exact proposal binding; authorized reviewer; expiry and execution-time revalidation. |
| Tool outcome | Simulated tool identifier, result, timing, outcome | Linked to authorized proposal and request; no live side effect. |
| Audit | Event type, actor/service, organization, timestamp, correlation, outcome, resource references | Access controlled and tenant scoped; minimize content; retention policy unresolved. |
| Optional feedback/configuration | Response feedback; curated knowledge/admin settings | MVP-Should only; organization scope and attribution. |

MariaDB 10.11.16 is the primary source of truth. InnoDB transactions and foreign keys are required for modeled relational integrity; JPA/Hibernate and MariaDB-compatible migrations must be version-pinned and verified. MariaDB's JSON type is an alias for LONGTEXT with JSON validation, not a native binary JSON type; indexing must use MariaDB-supported mechanisms and measured access patterns. InnoDB full-text search is available for supported text columns, with tokenization and stopword limitations. The vector retrieval alternative remains undecided. Transaction boundaries should preserve request/approval/execution linkage and prevent stale or duplicate action transitions. The exact schema, migrations, indexing, database roles, encryption, key management, backup, retention, and deletion decisions are implementation work, not assumed capabilities.

## 17. Authentication and Authorization Architecture

- **Authentication:** Spring Security OAuth2 Client provides optional provider-agnostic OIDC authorization-code login. It is disabled until configured with an HTTPS issuer, client ID, and client secret; Spring Security validates the OIDC response.
- **Session:** Authentication uses a server-side session with session-fixation migration, CSRF protection, and Secure/HttpOnly/SameSite=Lax cookie defaults.
- **Principal:** The backend resolves the exact provider issuer and case-sensitive OIDC `sub` to the global `IdentityPrincipal`. First login may provision global identity records only; disabled principals and unlinked identities are rejected.
- **No tenant grant:** Login does not create membership or assign roles. The authenticated principal selects from their own active memberships; the session stores a membership ID, not a client-supplied organization ID.
- **Authorization:** `TenantAuthorizationService` revalidates the server-resolved organization context and requires an explicit active permission grant through an active role. Missing grants deny access. Future business operations must also enforce resource and action policies before access and again before simulated execution.
- **Reviewer:** Approval rights are explicit and scoped to organization and action; viewing a proposal is not approval.
- **AI service:** A service identity and internal-call authentication/transport controls must be designed; AI responses remain untrusted and cannot assert user authority.
- **Client:** UI route hiding and client-side checks are usability features only; API policy is authoritative.
- **Open decisions:** Provider deployment/secret rotation, MFA, TLS termination, permission vocabulary, role mapping and administration, reviewer role assignment, and service-to-service identity. No permission catalog entries or role assignments are seeded.

## 18. Organization-Level Data Isolation

1. Organization context is derived from verified server-side authentication or service context.
2. Every organization-owned relational object, vector query, workflow state, proposal, approval, audit query, and optional feedback/configuration record is associated with an organization.
3. Spring Boot enforces tenant/resource scope on all reads, writes, status transitions, and configuration operations; opaque IDs do not grant access.
4. Knowledge search applies organization and user permission filters before candidate content is passed to the AI service/model.
5. Agent state and internal API payloads are correlated and isolated by request and organization; no state reuse may expose another context.
6. Source names, snippets, errors, analytics, and audit views are subject to the same access checks.
7. Acceptance tests use at least two organizations and differing user permissions, verifying request, knowledge, proposal, approval, and audit denial.
8. If Redis is introduced later, cache keys and invalidation include tenant, permission, and freshness context. Redis is not part of MVP correctness.

## 19. API Communication Architecture

### Browser to Spring Boot

- HTTPS business API documented with OpenAPI/Swagger.
- Axios sends authenticated browser requests with the server-side session cookie and CSRF header.
- The API validates identity, organization, payload, resource, and operation; client-side checks are not trusted.
- API errors return safe, truthful states without protected data.

### Spring Boot to FastAPI

- Internal bounded API contract protected by a configured bearer token; Spring Boot remains the API authority for business state.
- The public analysis operation requires the analysis permission, applicable request-read permission, and `knowledge:retrieve`; Spring Boot resolves request text and eligible chunks under the active membership before invoking FastAPI.
- Request includes only support/request identifiers, bounded question, options, eligible knowledge references/content, and correlation ID. It contains no client-supplied identity, organization, membership, or permission claims.
- FastAPI returns bounded content and source metadata; Spring Boot validates IDs, correlation, response bounds, allowed recommendation/reason combinations, and exact citation metadata before persisting the result.
- FastAPI exposes no unauthenticated public tool-execution endpoint.
- The Java caller uses finite connect/read timeouts (combined configuration capped at 10 seconds) and at most one retry only for a connection refusal; it does not retry timeouts or HTTP responses. It permits plain HTTP only to loopback; remote HTTPS uses a configured trust certificate and normal hostname validation. Compose keeps the AI service on a private network by default; enabling the OpenAI override grants outbound network access, which must be constrained separately by deployment egress policy.

### FastAPI to LLM provider

- Provider adapter isolates OpenAI request/response handling behind a provider-neutral interface; it remains disabled unless provider, model, and credentials are configured.
- Only task-relevant, permission-eligible data is sent; secrets and unnecessary personal data are excluded.
- Provider credentials/configuration are supplied from trusted configuration outside prompts/source control.
- Provider data terms and organizational approval are required before non-synthetic organizational data is processed.

### Backend to persistence and simulated tools

- Spring Data JPA/Hibernate accesses MariaDB 10.11.16 under organization-scoped business rules.
- The current phrase-search path applies permission constraints before returning content; the long-term Knowledge Agent retrieval technology remains undecided.
- Only validated, authorized, human-approved actions reach the simulated dispatcher.
- Redis, if later justified, is optional and cannot become the source of truth.

## 20. Error Handling and Resilience

- **Finite deadline:** The Python graph defaults to an 8-second deadline (maximum 10); Java client connect/read timeout configuration is capped at 10 seconds total. Provider calls and SDK retries are bounded within the graph deadline. The end-to-end 10-second SRS target requires consolidated measurement, including authorization and retrieval.
- **Retries:** Java retries at most once after a connection refusal only; it does not retry timeouts or HTTP responses. Python provider SDK retries are bounded by `LLM_MAX_RETRIES` (0–2) and the graph deadline. A provider retry may incur additional model cost. Authorization/policy denials and malformed responses are not retried.
- **AI/provider failure:** Mark unavailable/failed or offer escalation; never treat invalid or missing model output as verified facts or successful action.
- **Retrieval failure/no evidence:** State that an answer cannot be verified; offer clarification/escalation.
- **Policy/authentication failure:** Fail closed for protected content, approval, and tool execution.
- **Approval failure:** Missing, rejected, expired, changed, or unvalidated approval prevents execution.
- **Persistence/audit failure:** Do not report a fully successful workflow when critical state or audit persistence fails; avoid unsafe replay.
- **Tool timeout:** Return failed/unknown as appropriate; no success claim without confirmed result.
- **Status:** Java backend state is authoritative. UI must not substitute a cached model narrative for current status.
- **No production resilience claims:** This logical architecture does not define availability, disaster recovery, or production SLA.

## 21. Security and Trust Boundaries

```mermaid
flowchart LR
    U["Employee / Approver<br/>untrusted content and decisions"]
    B["Browser<br/>React + Axios"]
    subgraph TB1["TB-1: Authenticated application boundary"]
        API["Spring Boot API<br/>trusted identity context<br/>deterministic policy"]
        DB[("MariaDB 10.11.16<br/>tenant-scoped data")]
        Sim["Allow-listed simulation<br/>no live side effect"]
    end
    subgraph TB2["TB-2: Internal AI boundary"]
        FastAPI["FastAPI<br/>bounded AI contract"]
        Graph["LangGraph<br/>request-scoped state"]
    end
    subgraph TB3["TB-3: External provider boundary"]
        Provider["OpenAI provider<br/>optional external boundary"]
    end
    U --> B
    B -->|"OIDC login; server-side session cookie"| API
    API -->|"authorized data access"| DB
    API -->|"minimum necessary, eligible context"| FastAPI
    FastAPI --> Graph
    Graph -->|"untrusted prompt/context"| Provider
    Provider -->|"untrusted output"| Graph
    Graph --> FastAPI
    FastAPI -->|"bounded output / proposal"| API
    API -->|"only after policy + human approval + revalidation"| Sim
    Sim -->|"simulated outcome"| API
```

### Trust boundaries

| Boundary | Trust interpretation | Architectural control |
|---|---|---|
| Browser -> Spring Boot | Browser and all client fields are untrusted. | Authenticate; derive principal/organization server-side; validate inputs and authorize each operation. |
| Spring Boot -> FastAPI/LangGraph | AI service is a constrained processor, not a policy authority. | Bearer-token internal contract, minimum data, request correlation, finite timeouts, bounded retries, validate all output; deploy behind private networking/TLS. |
| FastAPI -> LLM provider | External third-party trust boundary; OpenAI adapter is optional. | Disabled by default, synthetic/demo data, data minimization, secret separation, provider review before real data. |
| Application -> MariaDB / retrieval component | Persistent organization data and any retrieval embeddings/index are sensitive. | Organization/user scope, controlled access, integrity linkage, audit and data lifecycle review; retrieval provider boundary remains undecided. |
| Backend -> simulated tools | Side-effect boundary, although MVP effects are simulated. | Strict allow-list/schema, deterministic authorization, human approval, revalidation, bounded simulation. |
| Human approver -> approval API | Human decision is trusted only after identity and role verification. | Explicit decision, exact proposal binding, expiry, audit; approval does not override policy. |
| Operator/admin -> configuration | Privileged configuration boundary. | Explicit role, organization scope, attributable changes; prevent silent tool expansion. |

### Mandatory security properties

- Treat LLM output, request/ticket descriptions, retrieved documents, citations, and tool parameters as untrusted input.
- Enforce authorization in deterministic Spring Boot policy, never solely in prompts or LLM responses.
- Filter knowledge by organization and user permissions before it reaches the model.
- Require human approval for each enabled MVP simulated action and revalidate at execution time.
- Keep all MVP external actions simulated; no direct enterprise integrations or production credentials.
- Audit sensitive request, retrieval, policy, approval, configuration, and tool workflows.
- Store secrets outside source control; never commit them to Git or place them in prompts/logs.
- Do not assume encryption, network segmentation, immutable audit, secret vault, or production controls exist until designed and evidenced.

## 22. Observability and Audit Architecture

- Instrument frontend/API/AI-service request paths using OpenTelemetry where practical, propagating a correlation identifier across Spring Boot, FastAPI, LangGraph, and tool outcomes.
- Capture prototype-level request outcomes, latency, failures, approval decisions, and tool outcomes without unnecessary sensitive content.
- The architecture requires persisted audit events for material request lifecycle changes, retrieval source references/access context, deterministic policy decisions, approval/rejection, tool attempt/result, and enabled configuration changes. Application hooks now cover support-request reads/mutations, knowledge document/chunk/retrieval/grant operations, agent lifecycle, approval, tool policy/execution, selected denials, and first verified identity provisioning. Identity linking/disablement, organization membership, and RBAC grant/revoke mutations remain unaudited because those mutation paths are absent. Audit JPA callbacks block normal ORM update/delete but do not make the database tamper-proof; runtime DB privileges and external retention/monitoring are unverified.
- Include event type, timestamp, actor/service, organization, request/correlation identifier, outcome, and relevant proposal/resource reference where applicable.
- Do not put credentials, secrets, full prompts/documents, or unnecessary personal data into routine logs. Audit records are sensitive and tenant-scoped.
- MariaDB 10.11.16 remains the selected authoritative application store. V1–V6 have not been applied or runtime-verified. Broader audit persistence must be implemented before workflows that depend on complete audit coverage are enabled. An external SIEM, collector, alerting product, database-enforced immutable log storage, or specific retention policy is not selected.
- OpenTelemetry exporter/collector, trace sampling, metric cardinality, retention, access separation, and alert ownership are open decisions.
- A critical audit persistence failure must not result in a success-shaped approval/execution response.

## 23. Local Development Architecture

Initial development should run without Docker or Redis:

1. Run the React/TypeScript frontend from `frontend/web-app` with `npm install` and `npm run dev`; use its same-origin Vite proxy for `/api`, `/oauth2`, and `/login` during local development. See [Frontend Integration](FRONTEND_INTEGRATION.md).
2. Run the Spring Boot business API on the locally configured Java 25 runtime and Maven build.
3. Run the Python FastAPI service and LangGraph workflow in the selected Python environment.
4. Connect application services to MariaDB 10.11.16 using the local XAMPP environment and the `autonomous_enterprise_ai` database, with a synthetic/demo dataset. phpMyAdmin is the management interface. Do not assume that XAMPP or phpMyAdmin is the production deployment architecture.
5. Configure the optional OpenAI provider using external environment/secrets only; use synthetic/demo data until provider terms and organizational approval are confirmed.
6. Enable OIDC only after configuring the trusted issuer/client and redirect URI; keep the Secure session cookie enabled outside local HTTP development. No tenant access follows from authentication alone.
7. Use OpenAPI/Swagger for API inspection and OpenTelemetry instrumentation as configured; no external observability backend is assumed.
8. Use GitHub Actions for build/test automation; CI secrets use protected GitHub configuration and must not be stored in tracked files.

Developer-local configuration and test data must not include real secrets or real employee data. Optional Compose configuration is documented in [Deployment Guide](../../deployment/DEPLOYMENT_GUIDE.md); it is an evaluation package, not a replacement for the XAMPP local workflow or a production deployment model. It does not execute migrations. The current schema is not ready for a containerized launch unless an operator has separately supplied a compatible database initialized through an approved process.

## 24. Scalability and Future Evolution

### MVP scaling posture

- Keep the business backend a modular monolith to minimize deployment and distributed-consistency complexity.
- Keep the AI service as one bounded service because it has a distinct Python/LangGraph runtime; do not split logical agents into microservices.
- Use MariaDB 10.11.16 for relational workloads. The Knowledge Agent retrieval strategy remains open; measure retrieval quality and operational/security trade-offs before selecting infrastructure.
- Apply finite timeouts and bounded workflows; measure response p50/p95 using the SRS environment and target.
- Avoid availability, throughput, multi-region, or disaster-recovery claims not specified in the product requirements.

### Possible future evolution (not MVP commitments)

- Use the optional Compose package only for controlled evaluation; define and validate the hosting, secret, egress, database, backup, monitoring, and recovery controls before any shared or external deployment.
- Consider Redis only if measured latency/load needs justify caching and tenant-safe invalidation is designed.
- Evaluate a limited real integration only after separate threat modeling, identity/provider/data review, operational readiness, and explicit approved scope.
- Reassess service decomposition only when concrete independent scaling, ownership, or availability drivers justify it.
- Expand to additional workflows only with use-case-specific authorization, data, approval, evaluation, and threat-model reviews.

## 25. Architecture Risks and Trade-offs

| Risk / trade-off | Consequence | Architectural response / limitation |
|---|---|---|
| AI output is nondeterministic | Wrong answers, misleading classifications, or malformed proposals. | Label facts vs suggestions, validate structure/citations, escalate uncertainty, and keep authorization/action gates deterministic. |
| Permission-aware vector search is easy to misconfigure | Cross-organization disclosure may occur before UI filtering. | Filter before model input; test multiple tenants and permissions; treat a regression as a release blocker. |
| Human approval may create latency or fatigue | Lower convenience or reviewers may approve without adequate attention. | Show exact proposal and expected simulated effect; no broad standing approval; evaluate flow usability. |
| Modular monolith concentrates business responsibilities | Requires disciplined module boundaries and can become coupled. | Keep explicit API/domain boundaries; avoid microservices without an evidenced need. |
| Separate Python AI runtime adds operational boundary | Internal service failure, impersonation, or contract drift. | Defined bearer-token contract, minimum context, correlation, finite timeout/retry, and output validation; optional TLS and private Compose networking exist but have not been validated; token lifecycle and remote egress controls remain open. |
| Optional container package may be mistaken for deployment readiness | Unvalidated images, secrets, egress, schema, and backup behavior could expose data or fail at startup. | Treat it as evaluation packaging only; migrations remain unapplied, external egress filtering is required, and image/Compose behavior has not been built or validated. |
| OpenAI adapter is available but opt-in | Data-handling terms, latency, availability, and behavior require review. | Keep the adapter replaceable; disabled by default; synthetic data by default; provider review is a gate for real data. |
| Initial relational phrase search is not semantic retrieval | Exact phrase matching may miss relevant paraphrases, while permission changes can make candidate content ineligible. | Revalidate access in the relational query; label the baseline accurately; test quality and revocation behavior; evaluate long-term retrieval separately. |
| Auditability vs privacy/retention | More event detail improves investigation but increases sensitive data exposure and lifecycle burden. | Record decision-relevant metadata, minimize content, scope audit access, decide retention before real data. |
| OIDC login authenticates identity but does not authorize tenant access | A valid global principal may have no active membership, and provider or deployment settings may be incomplete. | Keep OIDC disabled until configured; create no membership at login; require the server-side membership context filter and explicit tenant permission check before business access. |
| Prototype controls may be mistaken for production controls | Stakeholders may overestimate readiness or assurance. | Explicitly label the prototype, document unresolved decisions, and make no certification or production-readiness claims. |

## 26. Open Architecture Decisions

1. **LLM provider:** The OpenAI adapter is implemented as an optional provider. Review data use/retention, regional handling, provider security, model behavior, cost, latency, and organizational approval before enabling it for real data.
2. **OIDC deployment and tenant authorization:** Configure the trusted provider, callback/TLS topology, secret storage and rotation, MFA expectations, and session operations. Define role mappings and secure grant-administration controls; the current RBAC checks are default-deny and client-supplied tenant identifiers are not authority.
3. **Service-to-service security:** Token lifecycle/rotation, private network exposure, and HTTPS/transport protection for the implemented Java bearer-token client.
4. **Approval validity:** The code uses a 15-minute default and rejects approvals against stale policy versions. Product/security governance must approve the duration, configuration ownership, and complete invalidation semantics before approvals are enabled.
5. **Data lifecycle:** Retention/deletion for requests, feedback, knowledge, embeddings, and audit events before real employee data is considered.
6. **Secrets management:** Approved local, CI, and later deployment secret storage/rotation/access approach; secrets must remain outside source control/Git.
7. **Database deployment controls:** MariaDB roles, encryption/key management, backup/restore, migration workflow, environment separation, and operational access.
8. **Observability deployment:** OpenTelemetry exporter/collector, storage backend, trace sampling, access controls, retention, alert ownership, and handling of sensitive attributes.
9. **API abuse controls:** Request size, rate/concurrency limits, provider cost guardrails, and operational response for the selected deployment.
10. **Tool catalog governance:** Who reviews/enables each simulation, its schema and expected effect, and who can disable it. No enabled tool until allow-list review is complete.
11. **Knowledge lifecycle:** Content owner/approver, permission metadata model, source freshness, and optional administrator management enablement.
12. **Redis:** Introduce only if measurement establishes a need; decide cache scope/invalidation only then.
13. **Deployment topology:** Optional Compose packaging exists, but hosting, TLS termination, secrets management/rotation, destination-restricted egress, database initialization, monitoring, backup/restore, and environment controls must be selected and validated before any shared or external deployment.
14. **Frontend metrics:** Whether a small Recharts view is needed for prototype evaluation, without expanding into a production analytics dashboard.
15. **Optional MVP-Should features:** Whether feedback and administrator knowledge/configuration are enabled.
16. **Knowledge Agent retrieval:** Compare a separate vector database, an external vector-search service, and temporary non-vector retrieval against quality, pre-retrieval permission filtering, revocation freshness, privacy/data handling, latency, cost, operations, and failure behavior. Do not select an alternative without evidence.

Until relevant decisions are resolved, use synthetic/demo data, keep dependent capabilities disabled, and do not claim that a future control is already present.

## 27. Architecture Traceability Matrix

| Architecture area | PRD alignment | SRS alignment | Use case / threat-model alignment |
|---|---|---|---|
| Product boundary and internal support request | PRD Sections 2, 5, 10, 15, 16 | SRS Sections 3–5, 14, 27 | UC-002, UC-003, UC-011; no live ticketing in MVP |
| Frontend and status/evidence presentation | PRD FR-004, FR-005, FR-013, FR-018, FR-020 | SRS-FR-004, SRS-FR-005, SRS-FR-013, SRS-FR-018, SRS-FR-020; SRS-NFR-006, SRS-NFR-008 | UC-003, UC-005, UC-006, UC-011 |
| Authoritative Java API and deterministic policy | PRD FR-001, FR-006, FR-008; NFR-001 | SRS-FR-001, SRS-FR-006, SRS-FR-008; SRS-AUTHZ-001–009; SRS-API-001–004 | UC-001, UC-008, UC-011; THR-001, THR-006 |
| Python/FastAPI and LangGraph bounded processing | PRD FR-006, FR-019; NFR-009, NFR-013 | SRS-AI-001–009; SRS-API-004–006, SRS-API-009; SRS-NFR-009, SRS-NFR-013, SRS-NFR-017–018 | UC-004, UC-006, UC-007, UC-012; THR-007, THR-008, THR-012, THR-013, THR-016 |
| Permission-aware MariaDB-backed knowledge metadata and unresolved retrieval | PRD FR-003, FR-015, FR-019; NFR-002–003 | SRS-FR-003, SRS-FR-015, SRS-TEN-001–007, SRS-RAG-001–009, SRS-DB-001–003 | UC-005, UC-014; THR-004, THR-008–010 |
| Approval and simulated tools | PRD FR-007–011, FR-014; Section 18 | SRS-FR-007–011, SRS-FR-014, SRS-HITL-001–010, SRS-TOOL-001–010 | UC-008–UC-010; THR-006, THR-011, THR-015, THR-021 |
| Organization isolation and authentication | PRD FR-001–003; NFR-001–002 | SRS-AUTH-001–006, SRS-AUTHZ-001–009, SRS-TEN-001–007 | UC-001, UC-003, UC-005; THR-001, THR-009, THR-017 |
| Audit and operational visibility | PRD FR-012, FR-018; NFR-004, NFR-011 | SRS-FR-012, SRS-AUD-001–009, SRS-REP-001–005, SRS-NFR-011 | UC-013; THR-003, THR-018 |
| Safe failure, timeouts, and resilience | PRD FR-020; NFR-005, NFR-007 | SRS-NFR-005, SRS-NFR-007, SRS-NFR-015–019, SRS-ERR-001–011, SRS-PR-001–008 | UC-002, UC-007, UC-010; THR-005, THR-020, THR-021 |
| Provider privacy and secrets | PRD FR-019; Sections 16–17 | SRS-NFR-003, SRS-NFR-013–014, SRS-AI-009, SRS-API-006, SRS-SEC-008–012, SRS-DB-007–008 | UC-002, UC-012; THR-014 |
| Optional admin/feedback and future components | PRD FR-016–017, Sections 15–16, 22 | SRS-FR-016–017, SRS-REP-004, SRS-DB-004; SRS-NFR-012 | UC-014–015; THR-019; optional features remain conditional |

This matrix points to existing approved requirements; it does not create new product scope. All referenced identifiers and their normative wording remain governed by the SRS.
