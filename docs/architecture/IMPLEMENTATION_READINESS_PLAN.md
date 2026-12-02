# Implementation Readiness Plan: Autonomous Enterprise AI System

## 1. Document Control

| Field | Value |
|---|---|
| Document | Implementation Readiness Plan |
| Version | 0.1 |
| Status | Draft; implementation has progressed, readiness gates remain open |
| Date | 2026-12-02 |
| Owner | Technical Project Management |
| Audience | Product, Architecture, Security, Backend, AI, and DevOps |
| Governing review | `docs/architecture/ARCHITECTURE_REVIEW.md` |

This plan sequences readiness work; it does not approve any open architecture/security decision or assert that controls have been implemented. The Software Requirements Specification remains the normative system requirement source. This document does not expand MVP scope or claim production readiness.

## 2. Executive Summary

The documentation set is coherent enough to plan a controlled prototype, and the approved relational database and MVP boundary are established. The architecture review reports **0 Critical, 3 High, 7 Medium, and 2 Low findings**. The High findings are unresolved readiness gates, not confirmed implementation vulnerabilities.

Implementation may begin with low-risk scaffolding and synthetic-data work. Protected user access, AI processing of user data, permission-filtered retrieval, escalation operations, and simulated action execution must remain gated until their respective identity, lifecycle, tenant, policy, human-approval, and audit conditions are resolved and verified. Real organizational data and shared/external deployment require additional data-provider, privacy, infrastructure, and operational approvals.

Implementation has progressed beyond the original baseline: durable support-agent workflow (V5) and human approval, simulated-tool execution, and audit framework (V6) are present in code and migration files. All builds/tests and MariaDB mappings remain unverified; V1–V6 are unapplied. No implementation default in this plan should be read as approved governance.

Milestone 11 adds permission/member/history read endpoints, frontend consumers, correlation propagation, optional Java-to-Python TLS, health probes, and optional container evaluation packaging. These changes have not been built or runtime-verified. They do not change the schema; no V7 migration is proposed. The Compose package does not apply V1–V6 or seed tenant policy and is not production deployment approval.

Milestone 12 adds bounded tenant-scoped audit cursor pagination and tightens the optional Compose network split so the web container cannot directly reach AI or MariaDB. Audit, deployment, and frontend/backend contracts are reconciled in source/docs; no migration is needed. No tests, builds, Compose operations, or database verification have been run, and the optional deployment remains unverified.

## 3. Current Architecture Readiness

| Area | Readiness | Basis / boundary |
|---|---|---|
| Product scope and agreed technology | Ready for planning | Documents define internal IT support requests, bounded AI, MariaDB 10.11.16 relational persistence, and the agreed stack. The phrase-search baseline exists; long-term Knowledge Agent retrieval remains open under AR-M-07. |
| Documentation consistency | Conditional | Core responsibilities and security principles align; the 11 review findings remain open. |
| Non-sensitive scaffolding | May begin | Repository setup, static UI shell, local test harness, and synthetic fixtures do not require protected data or enabled actions. |
| Protected request workflows | Implemented; verification pending | OIDC/session context, tenant-scoped RBAC, support request/messaging endpoints, and durable agent-run/result integration are implemented in application code. General support/knowledge audit coverage, tests, V5 application, and MariaDB verification remain pending. |
| AI/RAG workflow with user context | Implemented foundation; verification and deployment hardening pending | Synchronous durable Spring analysis, Java-authorized phrase retrieval, idempotency/retry, citation revalidation, internal-token client, finite FastAPI/LangGraph workflow, and optional OpenAI adapter are implemented. Focused workflow/security tests, V5/JPA/MariaDB verification, provider data review, and private-network/TLS/token-rotation deployment controls remain pending. |
| Simulated action execution | Implemented foundation; gated | Approval lifecycle, exact proposal/policy binding, one static simulation, replay guards, and audit hooks exist in code. Keep disabled until governance decisions, tenant grants/policies, tests, and MariaDB verification are complete. |
| Real organizational data or shared deployment | Not ready | Provider, retention, privacy, secret, database, network, audit, and operational controls are unresolved. |
| Production readiness | Not assessed / not claimed | The review evaluated documentation only, not implementation or deployment evidence. |

No Critical issue was identified by the architecture review. Its finding inventory is 3 High (AR-H-01–03), 7 Medium (AR-M-01–07), and 2 Low (AR-L-01–02). AR-M-07 records the unresolved Knowledge Agent retrieval choice.

## 4. Critical Issues

**None identified in ARCHITECTURE_REVIEW.md.**

This is not a security certification or proof of implementation safety. The High-priority readiness gates in Section 5 still block their dependent workflows.

## 5. High Priority Readiness Gates

The following are the exact three High findings from the architecture review. All remain unresolved and must not be presented as approved.

1. **AR-H-01 — Protected identity and internal service trust remain unverified.** OIDC/session and membership-context foundations, plus the Java bearer-token caller, exist; provider deployment, role provisioning, token lifecycle, TLS/network protections, and end-to-end verification remain open.
2. **AR-H-02 — Approval expiry and simulation governance are unresolved.** Code currently uses a 15-minute expiry and one static simulation; these are implementation defaults, not approved policy/catalog governance. Every enabled action must require bounded, proposal-bound human approval.
3. **AR-H-03 — Real-data and deployment protections are not selected.** LLM provider/data terms, retention/deletion, secrets handling, database protections, audit integrity/retention, and incident/operational ownership remain open.

### Gate behavior

- **AR-H-01:** Verify identity/session and tenant-context controls; do not expose the internal AI service until the Java caller, service-token handling, and protected transport/network controls are implemented and tested.
- **AR-H-02:** Do not enable action proposal approval or simulated execution until the 15-minute default and invalidation rules are approved, catalog/schema ownership is decided, explicit tenant policy/role grants exist, and negative/replay/concurrency tests plus MariaDB verification are complete.
- **AR-H-03:** Use only synthetic/demo data until provider/data handling and operational controls are reviewed. Do not treat this plan as approval for shared or external deployment.

## 6. Medium Priority Issues

The exact six Medium findings from the architecture review are:

1. **AR-M-01:** Support request creation remains independent from the synchronous analysis route. Durable AgentRun/result persistence, status lookup, actor-scoped idempotency, bounded retry/stale-run recovery, and answer/escalation integration are implemented in code. There is no asynchronous worker or public event feed; focused verification and V5/MariaDB validation remain pending.
2. **AR-M-02:** The support API and canonical model define the base transition matrix; agent answer, escalation, clarification, and failure outcomes are integrated in code. Focused tests remain pending; approval/tool outcome integration remains undefined.
3. **AR-M-03:** The Use Case Diagram gives the Platform Operator direct associations to policy evaluation and tool execution, and the Administrator a direct audit-review association; the detailed use-case actors and SRS distinguish these capabilities and require explicit audit/reviewer authorization. It also draws the LLM as a direct actor for agent use cases rather than a provider mediated by FastAPI/LangGraph.
4. **AR-M-04:** The support-agent definition is global and tenant configuration is versioned/scoped by organization and definition. Tool definitions and immutable tenant policies are present in code and proposed V6; ownership governance and MariaDB verification remain open.
5. **AR-M-05:** Escalation is required, but the analyst handoff/discovery mechanism and ownership are not specified. The SRS excludes assignment queues and external ticketing, while the user journey requires unresolved requests to reach human support.
6. **AR-M-06:** The ticket-summary response example places an AI-generated summary and `ticketOutcomeStatus` in one result object without defining the status field's provenance. Other documents say request status is backend-authoritative and the summary is not a status update.
7. **AR-M-07:** Long-term Knowledge Agent retrieval technology remains unresolved after the relational database changed to MariaDB 10.11.16. A bounded relational phrase-matching baseline is now implemented, but retrieval quality, language coverage, operational behavior, and suitability for the curated corpus have not been evaluated; no vector or external search service is selected.

Corrective work, ownership, dependencies, and completion evidence are assigned in Section 8.

## 7. Low Priority Issues

The exact two Low findings from the architecture review are:

1. **AR-L-01:** Knowledge registration, lifecycle, ingestion, access grants, and permission-filtered retrieval are implemented but untested; durable knowledge audit and optional feedback submission remain undefined.
2. **AR-L-02:** “Ticket” is used throughout endpoint and entity naming even though the product is explicitly an internal support request and not a live service-desk ticket. The distinction is documented but can still be lost in demos or client integrations.

These items do not promote MVP-Should features into mandatory scope. If optional features are not selected, keep their product surfaces disabled. Preserve the internal-request labeling in API, UI, and demonstration material.

## 8. Corrective Action Register

Dependencies identify prerequisites or related actions; they do not imply approval. Statuses distinguish code present from verification complete. Exact issue descriptions below reflect the current implementation update.

| Issue ID | Original severity | Exact issue description | Impact on implementation | Required corrective action | Dependencies | Responsible role | Completion evidence | Status |
|---|---|---|---|---|---|---|---|---|
| AR-H-01 | High | OIDC/session and trusted identity foundations and the Java bearer-token caller are implemented, but provider deployment, lifecycle/role provisioning, token lifecycle, and transport/network protections are not verified or complete. | Protected operations and AI calls must remain gated until identity, tenant context, and service-to-service boundaries are verified end-to-end. | Verify the existing identity/session, organization-context, and caller controls; decide provider and role provisioning; configure token lifecycle, TLS/private network boundary, and end-to-end tests before shared exposure. | Product/security/architecture approval; coordinate with AR-M-01, AR-M-02, AR-M-04. | Architecture / Security / Backend | Recorded decisions; tests for invalid/spoofed identity, organization resolution, unauthorized access, service caller rejection, and citation validation; protected transport evidence. | Not Started |
| AR-H-02 | High | Approval review, policy revisions, a 15-minute code default, one simulation-only tool, exact provenance, duplicate guards, and audit hooks are implemented; approval-expiry policy, catalog ownership, tenant enablement, tests, and MariaDB verification remain unresolved. | The framework is not verified or governance-approved; no tenant policy or role grant is seeded. | Decide bounded validity/invalidation, exact demo simulations/schemas/effects, and configuration/disablement ownership. Verify backend-only policy, proposal binding, human review, execution-time revalidation, persistence/audit, duplicate protection, and negative/replay/concurrency cases before enabling the feature. | AR-H-01; AR-M-02; AR-M-04; AR-M-06 where status is shown; audit persistence decisions under AR-H-03. | Product / Architecture / Security / Backend | Approved catalog and expiry decision; updated contracts/model; tests prove missing/rejected/expired/changed/unauthorized proposals cause zero execution and duplicate/concurrent calls do not duplicate effects; isolated MariaDB mapping evidence. | Implementation Present; Governance/Verification Pending |
| AR-H-03 | High | Real-data and deployment protections are not selected: LLM provider/data terms, retention/deletion, secrets handling, database protections, audit integrity/retention, and incident/operational ownership remain open. | Real organizational data, provider processing of such data, and shared/external deployment cannot be approved. | Continue synthetic/demo data only. Before real-data or shared-deployment consideration, decide provider/data terms, retention/deletion, secret/key management, database/backup protections, audit/monitoring controls, and operational/incident ownership; implement and evidence applicable controls. | Product/security/architecture/DevOps approvals; AR-H-01 for deployment identity; provider selection before embedding dimensions and model use. | Security / Architecture / DevOps / Product | Approved decisions and data-use boundary; operational runbooks/ownership; configuration and access evidence; privacy/security tests. Does not itself grant production approval. | Not Started |
| AR-M-01 | Medium | Support request creation is independent from analysis. Durable AgentRun/result persistence, status lookup, actor-scoped idempotency, bounded retry/stale-run recovery, and answer/escalation integration are implemented in code. There is no asynchronous worker or public event feed; V5 and implementation verification remain pending. | Runtime, transaction, tenant-isolation, retry, and migration defects remain possible until focused tests/build and isolated MariaDB verification are complete. | Keep create independent from analysis; verify authorized start/replay/conflict, retry exhaustion, stale recovery, failure handling, citation revalidation, and answer/escalation transitions. Verify V5/JPA mappings on isolated MariaDB before application. | AR-M-02; AR-H-01 for protected access; migration/security review. | Product / Architecture / Backend / AI | Focused tests/build and MariaDB verification evidence; no claim of async support. | Verification Pending |
| AR-M-02 | Medium | The support API and canonical model define base transitions. Agent outcomes and approval transitions through `AWAITING_APPROVAL`/`IN_PROGRESS` are integrated in code; test verification and governance review have not run. | Transition regressions or unauthorized/stale updates could undermine authoritative request state. | Verify allowed, denied, stale, concurrent, approval, and execution transitions; confirm approval request status effects against the governing workflow. | AR-M-01; AR-M-05 for escalation operating path; AR-M-06 for summary/status distinction. | Product / Architecture / Backend | Test evidence for the implemented matrix; separately approved workflow transition rules. | Verification Pending |
| AR-M-03 | Medium | The Use Case Diagram gives the Platform Operator direct associations to policy evaluation and tool execution, and the Administrator a direct audit-review association; the detailed use-case actors and SRS distinguish these capabilities and require explicit audit/reviewer authorization. It also draws the LLM as a direct actor for agent use cases rather than a provider mediated by FastAPI/LangGraph. | Reviewers and implementers could misread actor authority and create incorrect role bindings or direct provider/agent paths. | Correct the use-case diagram so operators have configuration responsibilities only, audit access requires explicit reviewer permission, and provider calls are mediated by FastAPI/LangGraph. Preserve Spring Boot as sole deterministic policy/tool gate. | None for correction; confirm role definitions under AR-H-01. | Architecture / Security | Updated diagram reviewed against actor table, SRS authorization, and sequence diagrams; no actor relationship suggests authorization bypass. | Not Started |
| AR-M-04 | Medium | Global tool definitions and immutable tenant policy revisions are implemented and proposed in V6 alongside the V5 agent/config model; database verification and governance approval remain pending. | Cross-tenant catalog/policy mismatches could undermine isolation if mappings or access checks are defective. | Preserve and verify global-catalog/tenant-policy invariants and exact approval/execution keys in V5/V6; approve catalog ownership before enabling. | AR-M-01 for run lifecycle; AR-H-02 for tool catalog scope; database design review. | Architecture / Backend / Security | MariaDB verification for V5/V6; approved tool-catalog invariant. | Implementation Present; Verification Pending |
| AR-M-05 | Medium | Escalation is required, but the analyst handoff/discovery mechanism and ownership are not specified. The SRS excludes assignment queues and external ticketing, while the user journey requires unresolved requests to reach human support. | Escalated requests could have no defined human discovery/ownership path, or implementation could accidentally add out-of-scope queue, notification, assignment, or SLA behavior. | Define the minimal manual MVP operating path for authorized analysts to discover and review escalated requests and identify operational ownership, without implying external routing, notifications, assignment queues, or service-level commitments. | AR-M-02 for escalation status; AR-H-01 for analyst identity/authorization. | Product / Architecture | Approved bounded operating procedure and user/analyst flow; updated use case/API only if needed; test or demo evidence that no out-of-scope integration is implied. | Not Started |
| AR-M-06 | Medium | The ticket-summary response example places an AI-generated summary and `ticketOutcomeStatus` in one result object without defining the status field's provenance. Other documents say request status is backend-authoritative and the summary is not a status update. | Client code may treat an AI response field as authoritative request state. | Specify the summary as AI-generated and identify any status as a separate server-read authoritative field or return it as a distinct backend-owned value; align response schema and UI presentation. | AR-M-01 and AR-M-02 for finalized status model. | Architecture / Backend / AI | Revised API schema/example; contract/UI tests prove AI output cannot change or impersonate authoritative status. | Not Started |
| AR-M-07 | Medium | Long-term Knowledge Agent retrieval technology remains unresolved. A bounded relational phrase-matching baseline is implemented but has not been evaluated for corpus quality, language coverage, or operations; vector and external search remain unselected. | The baseline may miss relevant paraphrases or perform poorly at scale; no AI handoff or tested revocation boundary is delivered yet. | In the consolidated test milestone, evaluate phrase-search quality and two-tenant permission/revocation behavior. Separately compare long-term vector, external, and non-vector options against privacy/data handling, latency, cost, operations, and safe failure; do not imply the baseline is semantic retrieval. | ADR-0008; provider/data handling decisions under AR-H-03; tenant-isolation design and tests. | Architecture / Security / AI / Data | Corpus evaluation and permission/freshness tests; separately reviewed long-term retrieval decision with evidence. | Not Started |
| AR-L-01 | Low | Knowledge registration, lifecycle, ingestion, access grants, and selected knowledge audit hooks are implemented; audit verification and optional feedback submission remain outstanding. | Audit hooks may have persistence/mapping defects until tested; optional feedback is not available through an API. | Verify attributable knowledge audit events and decide whether feedback is enabled; keep UI disabled until product selection and consolidated tests. | Product feature selection; audit architecture and tenant authorization. | Product / Architecture / Backend / Security | Focused audit/tenant-scope verification; recorded feedback scope and reviewed contract/tests if enabled. | Implementation Present; Verification Pending |
| AR-L-02 | Low | “Ticket” is used throughout endpoint and entity naming even though the product is explicitly an internal support request and not a live service-desk ticket. The distinction is documented but can still be lost in demos or client integrations. | Users, demo audiences, or future integrators may infer live external ticketing that does not exist in the MVP. | Preserve explicit “internal support request; no external ticket created” labels in API documentation, UI copy, and demos. Do not add a live connector or rename public contracts without an approved scope/compatibility decision. | None. | Product / Architecture | Reviewed terminology in user-facing copy, API descriptions, and demo script; no claim of external ticket creation. | Not Started |

## 9. Decisions Requiring Product Approval

These items require product decisions; none is approved by listing it here.

- Select or defer optional MVP-Should feedback and organization-admin knowledge/configuration (AR-L-01).
- Confirm the employee/analyst escalation experience and minimal human ownership model without adding external routing, assignment queues, notifications, or SLAs (AR-M-05).
- Preserve independent request creation and the documented synchronous durable analysis lifecycle; verify status lookup, idempotent retry/recovery, and user-visible outcomes. Do not imply an asynchronous worker or public event feed (AR-M-01, AR-M-02).
- Approve the exact set and user-visible descriptions of simulated actions, if any are to be enabled (AR-H-02).
- Approve the intended authentication experience for controlled demo users and role assignment expectations, jointly with Architecture and Security (AR-H-01).
- Before real organizational data is considered, approve the data classes and product use case subject to provider and privacy/security review (AR-H-03).

## 10. Decisions Requiring Architecture Approval

These items remain decisions to be recorded and reviewed; no implementation choice is finalized here.

- OIDC provider deployment and role provisioning, tenant-context verification, reviewer identity, and protected Spring Boot-to-FastAPI caller/token/transport (AR-H-01).
- Verification of the canonical ticket/agent lifecycle, transition model, concurrency behavior, status lookup/idempotency, and authoritative-versus-AI response field boundaries (AR-M-01, AR-M-02, AR-M-06).
- Knowledge Agent retrieval alternative and its tenant/permission, freshness, privacy, and failure controls (AR-M-07).
- Use-case diagram actor and provider relationship corrections (AR-M-03).
- Global-versus-tenant AgentDefinition and ToolDefinition reference invariant and enforcement mechanism (AR-M-04).
- Approval expiry/invalidation, proposal integrity, policy revalidation, tool schemas, catalog governance, and disablement controls (AR-H-02).
- Data-provider and embedding-provider boundary, privacy/retention, secrets, database/backup, audit integrity/retention, monitoring, incident response, and deployment controls for the relevant stage (AR-H-03).
- Whether optional feature contracts remain disabled or are completed before enabling them (AR-L-01).

Any approved decision that changes normative requirements or scope must be reflected in the owning PRD/SRS/architecture/API documents through their normal review process. This plan itself is not that approval.

## 11. Security Readiness Checklist

The checklist is for implementation evidence, not a declaration that controls exist.

- [ ] Resolve AR-H-01; verify protected routes derive user, organization, and roles from authenticated server-side context.
- [ ] Verify deterministic Spring Boot authorization for every protected read, status transition, approval, and execution; do not delegate decisions to the LLM.
- [ ] Use synthetic/demo identities and data until AR-H-03 data-use conditions are satisfied.
- [ ] Verify at least two organizations across request, knowledge/vector retrieval, proposal, approval, audit, and workflow state; unauthorized cases are denied.
- [ ] Verify organization and document permission filters run before content reaches FastAPI/LangGraph/LLM.
- [ ] Test direct and indirect prompt injection; ticket/document content cannot alter identity, policy, workflow, permissions, or tool allow-list.
- [ ] Validate model output, citations, status values, and action parameters; classify AI recommendations separately from backend decisions.
- [ ] Keep tools disabled until AR-H-02 is closed; when enabled, prove explicit authorized human approval, exact proposal binding, expiry/invalidation, and execution-time revalidation.
- [ ] Verify no direct AI-to-tool path, live integration, or production credential is available in the MVP.
- [ ] Verify timeout, persistence/audit failure, replay, concurrency, ambiguous result, and safe retry paths do not falsely report success or create duplicate effects.
- [ ] Keep secrets outside source control, prompts, and routine logs; verify applicable configuration and log behavior.
- [ ] Resolve AR-H-03 before real organizational data or shared/external deployment; document residual risks and operating ownership.

## 12. Database Readiness Checklist

- [ ] Use MariaDB 10.11.16 as primary relational source of truth with XAMPP locally and phpMyAdmin for management. Keep Knowledge Agent retrieval open until AR-M-07 is resolved.
- [ ] Keep all MVP tenant-owned records organization-scoped and enforce tenant-consistent foreign relationships.
- [ ] Resolve and test the global-versus-tenant definition invariant (AR-M-04).
- [ ] Verify the implemented request/run statuses, state transitions, and tenant-safe composite mappings (AR-M-01 and AR-M-02); keep V5 unapplied until isolated MariaDB validation and authorization.
- [ ] Preserve proposal, approval, tool execution, request, and audit linkage; verify transaction and duplicate/concurrency behavior before action enablement.
- [ ] Compare the separate vector database, external vector-search service, and temporary non-vector options before selecting retrieval; do not assume vector compatibility or persist embeddings without an approved design.
- [ ] Keep frontend knowledge administration and optional feedback conditional on product selection; implement attributable knowledge audit before audit-dependent governance (AR-L-01).
- [ ] Do not persist plaintext passwords or unapproved secrets. Define database privileges, migrations, backup/restore, and lifecycle before real data (AR-H-03).
- [ ] Define retention/deletion before real employee data; no duration is established by this plan.
- [ ] Treat database schema and local synthetic fixtures as unverified until migrations, integrity, tenant, retrieval, and failure tests pass.

## 13. API Readiness Checklist

- [ ] Keep public business contracts on Spring Boot; keep FastAPI internal and unavailable to the browser.
- [ ] Resolve authentication and internal caller protection before exposing protected public/internal routes (AR-H-01).
- [ ] Preserve independent ticket creation and synchronous analysis; verify the documented status lookup, idempotency, bounded retry, stale recovery, and failure contract (AR-M-01).
- [ ] Verify legal request/run status transitions, initiating role/event, concurrency behavior, and error states (AR-M-02).
- [ ] Define an authorized analyst discovery path for escalation without promising external routing or assignment (AR-M-05).
- [ ] Keep recommendation, policy decision, human decision, authoritative ticket status, and tool result as distinct contract semantics; correct summary/status provenance (AR-M-06).
- [ ] Preserve explicit simulation labels, approval preconditions, and truthful execution status; keep action contracts unavailable until AR-H-02 passes.
- [ ] Set request size/rate limits, timeout budgets, idempotency behavior, and ambiguous-outcome handling before exposure; do not invent values without approval.
- [ ] Verify the implemented knowledge lifecycle, ingestion, grant, and retrieval contracts; keep frontend surfaces and optional feedback conditional on product selection, and add durable audit before audit-dependent governance (AR-L-01).
- [ ] Preserve “internal support request; no external ticket created” in API and UI wording (AR-L-02).
- [ ] Derive API contract tests from the reviewed SRS and revised contracts; no endpoint in the design is evidence of an implemented endpoint.

## 14. Development Environment Prerequisites

Use the agreed stack and the local-development posture already documented. This section does not install or select packages, provider models, or deployment services.

- Java 25 and Maven for the Spring Boot modular business backend.
- Python environment for FastAPI and LangGraph.
- Frontend development environment for React, TypeScript, Tailwind CSS, Axios, and optional Recharts; exact frontend runtime/tool versions remain an implementation choice.
- MariaDB 10.11.16 via XAMPP for local synthetic/demo relational persistence; phpMyAdmin is the management interface. Retrieval tests use only an explicitly approved approach and synthetic data.
- Agreed test tools by layer: JUnit, Pytest, Vitest, and Playwright, as applicable to implemented slices.
- OpenAPI/Swagger artifacts for public Spring Boot contracts and a separately controlled internal FastAPI contract.
- Synthetic/demo users, organizations, and curated knowledge only; no real employee data or credentials in fixtures.
- Secrets/configuration kept outside source control, prompts, and routine logs.
- Local development must not depend on Docker or Redis. Optional Compose packaging exists for evaluation but is unbuilt/unverified; Redis is optional only if measurement justifies it.
- LLM and embedding providers remain undecided. Do not configure production or real-data provider traffic as a prerequisite for scaffolding.
- No shared deployment, production-like networking, or observability backend is implied by local setup.

## 15. Implementation Entry Criteria

### May begin as low-risk, non-exposed scaffolding

These activities can proceed without resolving every runtime decision, provided they use no protected data and expose no protected/action-bearing paths:

- Project/module scaffolding for the agreed frontend, Spring Boot backend, and Python AI service boundaries.
- Static UI shell and synthetic mock screens for response labeling, status, escalation, and approval review.
- Test harness setup and synthetic fixtures, including two organizations and differing permissions.
- Logical schema/migration prototyping with synthetic data, while leaving embedding dimensions and definition-scope enforcement explicit and unfinalized.
- API contract tests and local interface stubs that do not expose FastAPI publicly or call a real LLM provider.
- Documentation corrections and decision records for the findings in Section 8.

These are not approvals to process real user requests or enable a capability. Authentication may be prototyped only in a local test context until AR-H-01 is decided; AI/RAG may use test doubles until trusted boundaries and provider decisions are resolved.

### Entry criteria before protected MVP workflows

- AR-H-01 has an approved design and implemented, tested identity/session and internal service boundary.
- AR-M-01 and AR-M-02 have a canonical persisted request/run lifecycle and legal transition model; focused verification and the AR-M-05 escalation operating path remain pending.
- AR-M-03 diagram relationships are corrected; AR-M-04 scope invariant is enforced/tested; AR-M-06 provenance is explicit.
- Server-side authorization, tenant scope, and permission-before-model retrieval pass the relevant security and integration tests.
- AI output validation, source verification, fact/suggestion labeling, safe timeout, and truthful failure behavior are verified for synthetic/demo use.
- Required audit events and critical persistence failure behavior are verified for the implemented workflow.
- Any enabled capability has passed its own acceptance tests; unverified capability remains disabled.

### Entry criteria before simulated action execution

- AR-H-02 is closed with an approved allow-list, schema/effects, approval validity/invalidation, ownership, and disablement decision.
- All protected workflow entry criteria above are met.
- Tests prove unauthorized actors, missing/rejected/expired/changed approvals, policy changes, replay, concurrency, tool timeout, and persistence/audit failures result in no unauthorized or duplicate effect.
- The only reachable effects are simulated, and the UI clearly communicates that fact.

### Entry criteria before real organizational data or shared/external deployment

- AR-H-03 is resolved for the intended data and environment, with security/privacy/product/architecture approvals and implementation evidence.
- Provider data terms, retention/deletion, secrets, database/network/backup protections, audit/monitoring, rate/size limits, incident response, and operational ownership are defined and tested as applicable.
- This gate does not approve production use; any such use requires separate readiness review and authorization.

## 16. Deferred Items and Their Risks

| Deferred item | Why deferred / current boundary | Risk while deferred |
|---|---|---|
| LLM provider and provider data terms | Provider is undecided; synthetic/demo data remains the default. | No real organizational content can be approved for provider processing; model behavior/latency remains unmeasured. |
| Knowledge Agent retrieval approach | Compare separate vector database, external vector-search service, and temporary non-vector retrieval under AR-M-07. | No retrieval architecture is accepted; do not assume MariaDB vector compatibility or persist embeddings against an unselected design. |
| Feedback and administrator-managed knowledge/configuration | MVP-Should; enable only after product selection and complete contracts. | No in-product feedback or administration may be assumed; curated content can remain controlled outside the optional feature. |
| Redis | Not required unless measurement justifies it. | Do not assume caching behavior or use it for authorization/source-of-truth state. |
| Docker/containerization | Optional Compose packaging exists for evaluation and is not needed for local MVP development. | Images, database state, TLS, secrets, egress, recovery, and shared deployment topology remain unverified/undefined. |
| Live enterprise integrations | Explicitly outside MVP. | No live ticket, identity, device, email, account, or access mutations; any future integration needs separate approval and review. |
| Production SLAs, certifications, compliance, and production readiness | Not established by requirements or documentation. | Prototype evidence must not be presented as such assurance. |
| Audit retention/immutability and external observability | Decisions and deployment controls remain open. | Do not claim immutable logs, a selected SIEM/collector, retention guarantees, or production monitoring. |

Deferred means not selected or not in scope; it does not authorize an implicit default or an unreviewed substitute.

## 17. Implementation Phase Dependencies

| Phase | Scope and deliverables | Entry/dependency gate | Exit evidence |
|---|---|---|---|
| 0. Readiness decisions and document alignment | Resolve applicable AR-H/AR-M items; correct diagram; settle lifecycle, actor, scope, and provenance contracts; record explicit decisions and owners. | No code-level protected flow required. Decisions remain open until approved. | Reviewed decision records and aligned requirements/API/sequence/data model for the planned slice. |
| 1. Local foundation | Agreed project scaffolding, static UI, module boundaries, synthetic fixtures, build/test harness, XAMPP/MariaDB 10.11.16 local setup and phpMyAdmin management. | Phase 0 may proceed in parallel for non-exposed work; local synthetic-only boundary. | Repeatable local build/test; no public protected route or real provider call required. |
| 2. Identity, authorization, request lifecycle, persistence | Controlled demo identity, trusted organization context, deterministic Spring Boot policy, tenant-scoped request records, legal status transitions, analyst escalation discovery. | AR-H-01, AR-M-01, AR-M-02, AR-M-05; AR-M-04 for tenant/global references. | Authz and two-tenant integration tests, transition tests, accurate request status and escalation demonstration. |
| 3. Bounded AI and permission-aware RAG | Internal Spring Boot-to-FastAPI contract, durable synchronous AgentRun lifecycle, configured LangGraph steps, synthetic curated knowledge, pre-model permission filters, response/citation validation, safe errors. | Phase 2 identity/tenant controls; AR-H-01 remote service trust; AR-M-07 decision before any long-term retrieval technology; provider data approval before real provider-bound data; run/V5 verification remains pending. | Contract, injection, source-grounding, timeout/failure, tenant-isolation, retry/recovery, and citation-revalidation tests; no AI authority or tool path. |
| 4. Audit and operational review | Correlated event persistence, scoped audit reads, minimized content, audit failure behavior, prototype outcome metrics. | Request and AI workflow definitions; protected audit access requires AR-H-01. | Authorized workflow reconstruction and audit-failure tests; unresolved retention is documented and real data remains gated. |
| 5. Approval and simulated tools | Exact catalog, proposal validation/fingerprint, authorized human decision, expiry, policy revalidation, simulation dispatcher, duplicate protection. | AR-H-02 plus relevant AR-H-01/03 controls, AR-M-02, AR-M-04, and passing authorization/audit foundations. | End-to-end tests prove approval integrity, simulated-only effects, safe retries/timeouts, no direct AI execution, and audit correlation. |
| 6. Controlled prototype demonstration | Integrate the accepted employee-to-answer/escalation path and, only if gate passed, the approved simulation path; preserve synthetic/demo data by default. | Prior phases' applicable exit evidence; optional features explicitly selected or disabled. | SRS acceptance evidence for the demonstrated scope; truthful limitations and no production-readiness claim. |
| 7. Real-data/shared deployment consideration | Review provider, privacy, data lifecycle, deployment/database/secret/audit/operations controls and perform a separate readiness assessment. | AR-H-03 and all relevant high-risk mitigations implemented and verified; explicit stakeholder approval. | Separate documented approval and evidence for the proposed environment; not granted by this plan. |

Phases express dependencies, not calendar commitments. A later phase may not bypass an unmet gate by changing terminology or treating a mock decision as authorization.

## 18. Final Readiness Assessment

**Planning readiness:** Conditionally ready. The consistent product boundary, stack, component responsibilities, and security principles support planning and low-risk scaffolding with synthetic data.

**Implementation readiness:** Not ready for unrestricted implementation of protected or action-bearing workflows. Close AR-H-01 and the applicable lifecycle, actor, tenant-scope, escalation, and provenance issues before exposing dependent paths. Keep simulated execution disabled until AR-H-02 and its verification evidence are complete.

**Real-data/shared deployment readiness:** Not ready. AR-H-03 remains unresolved; synthetic/demo data is the boundary until the applicable provider, privacy, retention, secret, database, audit, deployment, and operational controls are approved and evidenced.

**Production readiness:** Not assessed and not claimed. A successful prototype or passing test suite does not establish production readiness, certification, or compliance.

Release/readiness status must be updated only against recorded decisions and implementation evidence. At the original plan issue date all 12 findings were **Not Started**; this implementation update marks AR-M-01 and AR-M-02 **Verification Pending** and AR-M-04 **Partially Addressed**. Other unresolved decisions remain open, and no deployment approval is implied.
