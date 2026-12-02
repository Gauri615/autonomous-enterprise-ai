# Canonical Logical Database Model: Autonomous Enterprise AI System

## 1. Document Control

| Field | Value |
|---|---|
| Document | Canonical logical database model and ER diagram |
| Authority | [DATABASE_MODEL_RECONCILIATION.md](./DATABASE_MODEL_RECONCILIATION.md) |
| Status | Logical architecture; physical implementation is partial |
| Relational target | MariaDB 10.11.16 |
| Local target | XAMPP, database `autonomous_enterprise_ai`; current server settings, version, page size, SQL modes, grants, and connection health are unverified |

This document summarizes the canonical logical model for the Autonomous Enterprise AI System. The canonical reconciliation document (`DATABASE_MODEL_RECONCILIATION.md`) controls if any summary or description here is unclear or inconsistent. This document describes a logical data model; it is not a claim that every logical entity, relationship, index, or constraint is implemented in application code or present in the target MariaDB database.

## 2. Scope and Implementation Status

The logical model defines the organization and identity foundation, tenant RBAC, internal support requests and conversation messages, curated knowledge metadata and citations, agent workflows, governed simulated actions and approvals, attributable audit events, and optional feedback/evaluation entities.

The implementation status is strictly differentiated across logical model, implemented application code, migration-file presence, and actual database state:

- **Implemented persistence slice:** Application persistence covers identity, tenant RBAC, support requests/messages, knowledge documents/chunks/grants/citations, durable support-agent configuration/runs/events, approval, simulated-tool policy/execution, and selected audit hooks/read access. V1–V6 migration files are present in `backend/enterprise-api/src/main/resources/db/migration`.
- **Migration execution status:** V1–V6 exist in the repository but have **NOT** been applied to MariaDB. V5/V6 and all corresponding entity mappings remain subject to DDL/JPA and MariaDB verification.
- **Functional boundaries:** Authentication, broader identity recovery, account recovery, and external identity provider integration procedures are not implemented by that persistence slice.
- **Other entities unimplemented:** Agent, approval, execution, audit, and optional feedback/evaluation entities remain logical architecture and documentation; they have no application implementation or migration files in this project, and their actual presence in MariaDB remains unverified.
- **Database target vs. runtime verification:** MariaDB 10.11.16 is the selected target, not proof of the currently running XAMPP server version. Current database contents, page size, SQL modes, grants, and connection health remain unverified.
- **DDL configuration:** `spring.jpa.hibernate.ddl-auto: none` remains strictly required.
- **Migration invocation:** Flyway migration execution is separately invoked (via an explicit build/migration command); do not imply automatic runtime migration on application startup.

## 3. Design Objectives

- Keep Spring Boot authoritative for verified identity context, tenant scope, deterministic authorization, request state, approval, and simulated execution. Database IDs, keys, AI output, or stored citations do not authorize actions.
- Keep tenant-owned records strictly organization-scoped and use tenant-aware composite relationships `(organization_id, parent_id)` and actor relationships `(organization_id, membership_id)` so a child record cannot point to another organization's parent or actor.
- Maintain global platform identity (`IdentityPrincipal`) separate from tenant membership episodes (`OrganizationMembership`) and trusted external logins (`ExternalIdentity`).
- Implement default-deny, allow-only RBAC with stable grant episodes (`MembershipRole`, `RolePermission`), capturing full attribution and lifecycle history without assuming PostgreSQL partial indexes.
- Revalidate current membership, role, document access, grants, and permission policy before knowledge retrieval reaches model input and whenever citations are displayed; a historical grant or citation is never lasting authorization.
- Recommend global versioned catalogs (`AgentDefinition`, `ToolDefinition`) coupled with immutable tenant-scoped configuration revisions (`OrganizationAgentConfig`) and policy revisions (`OrganizationToolPolicy`), without silently converting unresolved recommendations into approved physical DDL decisions.
- Enforce approval-bound simulated execution: exactly one logical execution per approval as a logical/recommended rule, with bounded attempt history recorded separately in `ToolExecutionAttempt`. No live enterprise actions are authorized or implemented.
- Preserve attributable, correlated, minimized evidence in `AuditEvent` across tenant and platform scopes without claiming database-enforced audit immutability.
- Keep `ResponseFeedback`, `EvaluationRun`, and `EvaluationResult` explicitly optional and outside the initial MVP persistence scope.
- Do not introduce vector/embedding storage decisions, training datasets, customer-data training, fine-tuning, model registries, or live external service-desk integrations.

## 4. MariaDB and Identifier Conventions

- **Relational engine:** MariaDB 10.11.16 is the selected relational system of record; InnoDB is the required storage engine for transactional integrity and foreign key enforcement. The superseded PostgreSQL/pgvector architecture is historical only.
- **Binary UUIDs:** Every logical UUID primary and foreign key uses physical `BINARY(16)` stored in canonical UUID octet order: the 32 hexadecimal digits of standard UUID text with hyphens removed, most-significant 64-bit half first, and each half big-endian (no byte swapping). Java generates version 4 UUIDs using `UUID.randomUUID()` (Java 25 provides no built-in UUIDv7 generator). Hibernate entity mappings require explicit `@JdbcTypeCode(SqlTypes.BINARY)`, not dialect defaults. Byte conversion was verified without a database; an isolated MariaDB 10.11.16 round-trip verification remains required.
- **Organization key:** Canonical organization slug bytes are stored in `VARBINARY(100)` matching lowercase ASCII `[a-z0-9]+(?:-[a-z0-9]+)*` (1–100 characters). Values are validated strictly at the application boundary; malformed values are rejected, never normalized or truncated.
- **External identity keys:** OIDC `issuer` is stored as strict UTF-8 bytes in `VARBINARY(480)`; `subject` is stored as exact ASCII bytes in `VARBINARY(255)`. These are exact, case-sensitive byte keys without trimming, lowercasing, or normalization. The 480-byte issuer limit is an application policy, not an OIDC standard limit. Global unique key `(issuer, subject)` applies across all rows regardless of link status (`LINKED` or `UNLINKED`); email is never an identity key.
- **InnoDB index budget:** The full `(issuer, subject)` key uses at most 735 bytes; including the 16-byte primary key suffix in secondary indexes totals 751 bytes, which fits within MariaDB's documented 768-byte InnoDB prefix limit even at a 4-KB page size. The actual local XAMPP page size remains unverified, but the design fits the smallest documented InnoDB page size. `VARBINARY` has no collation or space-padding semantics, preserving case and trailing byte significance.
- **Temporal instants:** Model instants as UTC `DATETIME(6)` under an application-enforced UTC contract.
- **Data types and flags:** MariaDB `JSON` is text-backed with JSON validation syntax; it is not PostgreSQL JSONB. Persisted JSON must remain bounded and application-validated. `BOOLEAN` is a logical flag whose physical mapping (such as `TINYINT(1)`) must be verified against target MariaDB configurations.

## 5. Canonical Entity Overview

The canonical model consists of exactly 25 core logical entities and three optional entities. `IdentityPrincipal` represents global platform identity, while `OrganizationMembership` represents an organization-scoped association episode. A principal may hold multiple external identity bindings and multiple membership episodes across multiple organizations.

| Group | Canonical entities | Scope and ownership |
|---|---|---|
| Organization, identity, and RBAC | `Organization`, `IdentityPrincipal`, `ExternalIdentity`, `OrganizationMembership`, `Role`, `PermissionCatalog`, `MembershipRole`, `RolePermission` | Tenant root (`Organization`); platform-global (`IdentityPrincipal`, `PermissionCatalog`); remaining entities are tenant-scoped |
| Support | `SupportRequest`, `RequestMessage` | Tenant-owned internal IT support request and ordered conversation messages |
| Knowledge | `KnowledgeDocument`, `KnowledgeChunk`, `KnowledgeDocumentRoleGrant`, `KnowledgeDocumentUserGrant`, `MessageSource` | Tenant-owned curated knowledge source metadata, text chunks, ACL grant episodes, and message citation mappings |
| Agents | `AgentDefinition`, `OrganizationAgentConfig`, `AgentRun`, `AgentEvent` | Platform-global catalog (`AgentDefinition`); tenant configuration revisions, workflow runs, and append-oriented event history |
| Governed simulated tools and approval | `ToolDefinition`, `OrganizationToolPolicy`, `ApprovalRequest`, `ToolExecution`, `ToolExecutionAttempt` | Platform-global catalog (`ToolDefinition`); tenant policy revisions, proposal approvals, simulated executions, and invocation attempts |
| Audit | `AuditEvent` | Attributable, correlated event record; scoped to `TENANT` or `PLATFORM` according to strict scope/actor integrity rules |
| Optional (outside initial MVP persistence scope) | `ResponseFeedback`, `EvaluationRun`, `EvaluationResult` | Tenant-scoped user feedback and offline agent evaluation batches; optional and outside initial MVP persistence |

Entity naming notes:
- `SupportRequest` explicitly represents the internal IT request; it is not an external service-desk ticket.
- `RequestMessage` represents a single ordered request conversation message.
- There are no authoritative `User`, `AppUser`, `UserRole`, `Ticket`, `TicketComment`, or generic `Feedback` entities in the canonical model.

## 6. Entity Relationship Diagram

The diagram summarizes the canonical relationships; it does not display every column in composite FKs or every all-null/all-present tuple constraint. Sections 7–17 and the reconciliation document define those details. Optional entity families are shown but are outside the initial MVP persistence scope.

```mermaid
erDiagram
    Organization {
        UUID organization_id PK
        VARBINARY organization_key UK
        VARCHAR display_name
        VARCHAR status
        DATETIME created_at
        DATETIME updated_at
    }
    IdentityPrincipal {
        UUID identity_principal_id PK
        VARCHAR status
        DATETIME disabled_at
        DATETIME created_at
        DATETIME updated_at
    }
    ExternalIdentity {
        UUID external_identity_id PK
        UUID identity_principal_id FK
        VARBINARY issuer
        VARBINARY subject
        DATETIME verified_at
        DATETIME linked_at
        DATETIME unlinked_at
        DATETIME created_at
        DATETIME updated_at
    }
    OrganizationMembership {
        UUID membership_id PK
        UUID organization_id FK
        UUID identity_principal_id FK
        VARCHAR status
        DATETIME invited_at
        DATETIME activated_at
        DATETIME revoked_at
        DATETIME created_at
        DATETIME updated_at
    }
    Role {
        UUID role_id PK
        UUID organization_id FK
        VARCHAR role_key
        VARCHAR display_name
        VARCHAR description
        VARCHAR status
        DATETIME created_at
        DATETIME updated_at
    }
    PermissionCatalog {
        VARCHAR permission_key PK
        VARCHAR description
        VARCHAR status
    }
    MembershipRole {
        UUID membership_role_id PK
        UUID organization_id FK
        UUID membership_id FK
        UUID role_id FK
        VARCHAR status
        UUID granted_by_membership_id FK
        DATETIME granted_at
        UUID revoked_by_membership_id FK
        DATETIME revoked_at
    }
    RolePermission {
        UUID role_permission_id PK
        UUID organization_id FK
        UUID role_id FK
        VARCHAR permission_key FK
        VARCHAR status
        UUID granted_by_membership_id FK
        DATETIME granted_at
        UUID revoked_by_membership_id FK
        DATETIME revoked_at
    }
    SupportRequest {
        UUID request_id PK
        UUID organization_id FK
        UUID requester_membership_id FK
        UUID assigned_to_membership_id FK
        VARCHAR title
        TEXT description
        VARCHAR status
        DATETIME created_at
        DATETIME updated_at
        DATETIME resolved_at
        BINARY idempotency_key_hash
        BINARY request_fingerprint
        BIGINT row_version
    }
    RequestMessage {
        UUID message_id PK
        UUID organization_id FK
        UUID request_id FK
        UUID author_membership_id FK
        VARCHAR author_kind
        VARCHAR message_kind
        TEXT body
        DATETIME created_at
        BINARY idempotency_key_hash
        BINARY request_fingerprint
    }
    KnowledgeDocument {
        UUID document_id PK
        UUID organization_id FK
        UUID curated_by_membership_id FK
        VARCHAR document_key
        INTEGER revision
        VARCHAR title
        VARCHAR access_mode
        VARCHAR status
        DATETIME created_at
        DATETIME updated_at
    }
    KnowledgeChunk {
        UUID chunk_id PK
        UUID organization_id FK
        UUID document_id FK
        INTEGER chunk_number
        TEXT content
        DATETIME created_at
    }
    KnowledgeDocumentRoleGrant {
        UUID document_role_grant_id PK
        UUID organization_id FK
        UUID document_id FK
        UUID role_id FK
        VARCHAR status
        UUID granted_by_membership_id FK
        DATETIME granted_at
        UUID revoked_by_membership_id FK
        DATETIME revoked_at
    }
    KnowledgeDocumentUserGrant {
        UUID document_user_grant_id PK
        UUID organization_id FK
        UUID document_id FK
        UUID membership_id FK
        VARCHAR status
        UUID granted_by_membership_id FK
        DATETIME granted_at
        UUID revoked_by_membership_id FK
        DATETIME revoked_at
    }
    MessageSource {
        UUID organization_id PK, FK
        UUID message_id PK, FK
        UUID chunk_id PK, FK
        INTEGER source_rank
        DATETIME created_at
    }
    AgentDefinition {
        UUID agent_definition_id PK
        VARCHAR agent_key
        VARCHAR version
        VARCHAR status
        DATETIME created_at
        DATETIME updated_at
    }
    OrganizationAgentConfig {
        UUID organization_id PK, FK
        UUID agent_definition_id PK, FK
        INTEGER config_version PK
        BOOLEAN enabled
        UUID configured_by_membership_id FK
        DATETIME created_at
    }
    AgentRun {
        UUID agent_run_id PK
        UUID organization_id FK
        UUID request_id FK
        UUID agent_definition_id FK
        INTEGER config_version FK
        UUID requested_by_membership_id FK
        VARCHAR correlation_id
        VARCHAR status
        BINARY idempotency_key_hash
        BINARY request_fingerprint
        JSON result_metadata
        UUID result_message_id FK
        DATETIME started_at
        DATETIME completed_at
        BIGINT row_version
    }
    AgentEvent {
        UUID organization_id PK, FK
        UUID agent_run_id PK, FK
        INTEGER sequence_number PK
        VARCHAR event_type
        DATETIME occurred_at
    }
    ToolDefinition {
        UUID tool_definition_id PK
        VARCHAR tool_key
        VARCHAR version
        VARCHAR status
        BOOLEAN simulated_only
        DATETIME created_at
        DATETIME updated_at
    }
    OrganizationToolPolicy {
        UUID organization_id PK, FK
        UUID tool_definition_id PK, FK
        INTEGER policy_version PK
        BOOLEAN enabled
        BOOLEAN approval_required
        UUID configured_by_membership_id FK
        DATETIME created_at
    }
    ApprovalRequest {
        UUID approval_id PK
        UUID organization_id FK
        UUID request_id FK
        UUID agent_run_id FK
        UUID agent_definition_id FK
        INTEGER config_version FK
        UUID tool_definition_id FK
        INTEGER policy_version FK
        UUID requested_by_membership_id FK
        UUID decided_by_membership_id FK
        VARCHAR proposed_action
        VARCHAR proposal_fingerprint
        VARCHAR decision_status
        DATETIME requested_at
        DATETIME decided_at
        DATETIME expires_at
        BIGINT row_version
    }
    ToolExecution {
        UUID execution_id PK
        UUID organization_id FK
        UUID approval_id FK
        UUID request_id FK
        UUID tool_definition_id FK
        INTEGER policy_version FK
        UUID executed_by_membership_id FK
        VARCHAR correlation_id
        VARCHAR status
        DATETIME started_at
        DATETIME completed_at
    }
    ToolExecutionAttempt {
        UUID organization_id PK, FK
        UUID execution_id PK, FK
        INTEGER attempt_number PK
        VARCHAR outcome
        DATETIME started_at
        DATETIME completed_at
    }
    AuditEvent {
        UUID audit_event_id PK
        VARCHAR scope_kind
        UUID organization_id FK
        VARCHAR actor_kind
        UUID actor_membership_id FK
        UUID actor_identity_principal_id FK
        VARCHAR actor_service_key
        UUID membership_id FK
        UUID membership_role_id FK
        UUID role_permission_id FK
        UUID document_role_grant_id FK
        UUID document_user_grant_id FK
        UUID role_id FK
        VARCHAR permission_key FK
        UUID document_id FK
        UUID agent_definition_id FK
        INTEGER config_version FK
        UUID tool_definition_id FK
        INTEGER policy_version FK
        UUID request_id FK
        UUID agent_run_id FK
        UUID approval_id FK
        UUID execution_id FK
        VARCHAR correlation_id
        DATETIME occurred_at
        VARCHAR event_type
        VARCHAR outcome
        TEXT minimized_metadata
    }
    ResponseFeedback {
        UUID feedback_id PK
        UUID organization_id FK
        UUID request_id FK
        UUID message_id FK
        UUID submitted_by_membership_id FK
        SMALLINT rating
        DATETIME created_at
    }
    EvaluationRun {
        UUID evaluation_run_id PK
        UUID organization_id FK
        UUID initiated_by_membership_id FK
        UUID agent_definition_id FK
        INTEGER config_version FK
        VARCHAR dataset_version
        VARCHAR status
        DATETIME started_at
        DATETIME completed_at
    }
    EvaluationResult {
        UUID evaluation_result_id PK
        UUID organization_id FK
        UUID evaluation_run_id FK
        UUID agent_run_id FK
        UUID agent_definition_id FK
        INTEGER config_version FK
        VARCHAR case_key
        BOOLEAN passed
        DATETIME evaluated_at
    }

    IdentityPrincipal ||--o{ ExternalIdentity : links
    IdentityPrincipal ||--o{ OrganizationMembership : holds
    Organization ||--o{ OrganizationMembership : admits

    Organization ||--o{ Role : defines
    Organization ||--o{ MembershipRole : scopes
    OrganizationMembership ||--o{ MembershipRole : receives
    Role ||--o{ MembershipRole : assigned
    OrganizationMembership o|--o{ MembershipRole : grants_or_revokes
    Organization ||--o{ RolePermission : scopes
    Role ||--o{ RolePermission : has_permission_grant
    PermissionCatalog ||--o{ RolePermission : catalogs
    OrganizationMembership o|--o{ RolePermission : grants_or_revokes

    Organization ||--o{ SupportRequest : owns
    OrganizationMembership ||--o{ SupportRequest : requests
    OrganizationMembership o|--o{ SupportRequest : assigned_to
    Organization ||--o{ RequestMessage : scopes
    SupportRequest ||--o{ RequestMessage : contains
    OrganizationMembership o|--o{ RequestMessage : authors

    Organization ||--o{ KnowledgeDocument : owns
    OrganizationMembership o|--o{ KnowledgeDocument : curates
    Organization ||--o{ KnowledgeChunk : scopes
    KnowledgeDocument ||--o{ KnowledgeChunk : contains
    Organization ||--o{ KnowledgeDocumentRoleGrant : scopes
    KnowledgeDocument ||--o{ KnowledgeDocumentRoleGrant : has_grant_episodes
    Role ||--o{ KnowledgeDocumentRoleGrant : granted_to
    OrganizationMembership o|--o{ KnowledgeDocumentRoleGrant : grants_or_revokes
    Organization ||--o{ KnowledgeDocumentUserGrant : scopes
    KnowledgeDocument ||--o{ KnowledgeDocumentUserGrant : has_grant_episodes
    OrganizationMembership ||--o{ KnowledgeDocumentUserGrant : receives
    OrganizationMembership o|--o{ KnowledgeDocumentUserGrant : grants_or_revokes
    Organization ||--o{ MessageSource : scopes
    RequestMessage ||--o{ MessageSource : cites
    KnowledgeChunk ||--o{ MessageSource : cited_by

    AgentDefinition ||--o{ OrganizationAgentConfig : configured_for
    Organization ||--o{ OrganizationAgentConfig : owns_revisions
    OrganizationMembership o|--o{ OrganizationAgentConfig : configures
    OrganizationAgentConfig ||--o{ AgentRun : selected_by
    SupportRequest ||--o{ AgentRun : analyzed_by
    Organization ||--o{ AgentRun : scopes
    OrganizationMembership ||--o{ AgentRun : requests
    Organization ||--o{ AgentEvent : scopes
    AgentRun ||--o{ AgentEvent : emits
    AgentRun o|--o| RequestMessage : result_message

    ToolDefinition ||--o{ OrganizationToolPolicy : governed_by
    Organization ||--o{ OrganizationToolPolicy : owns_revisions
    OrganizationMembership o|--o{ OrganizationToolPolicy : configures
    OrganizationToolPolicy ||--o{ ApprovalRequest : authorizes_proposal
    Organization ||--o{ ApprovalRequest : scopes
    SupportRequest ||--o{ ApprovalRequest : concerns
    AgentRun o|--o{ ApprovalRequest : may_propose
    OrganizationMembership ||--o{ ApprovalRequest : requests
    OrganizationMembership o|--o{ ApprovalRequest : reviews
    ApprovalRequest ||--o| ToolExecution : authorizes
    OrganizationToolPolicy ||--o{ ToolExecution : exact_policy_version
    SupportRequest ||--o{ ToolExecution : records
    Organization ||--o{ ToolExecution : scopes
    OrganizationMembership ||--o{ ToolExecution : executes
    Organization ||--o{ ToolExecutionAttempt : scopes
    ToolExecution ||--o{ ToolExecutionAttempt : attempts

    Organization o|--o{ AuditEvent : tenant_scope
    OrganizationMembership o|--o{ AuditEvent : tenant_human_actor
    IdentityPrincipal o|--o{ AuditEvent : platform_human_actor
    OrganizationMembership o|--o{ AuditEvent : references_episode
    MembershipRole o|--o{ AuditEvent : references_grant
    RolePermission o|--o{ AuditEvent : references_grant
    KnowledgeDocumentRoleGrant o|--o{ AuditEvent : references_grant
    KnowledgeDocumentUserGrant o|--o{ AuditEvent : references_grant
    Role o|--o{ AuditEvent : references
    PermissionCatalog o|--o{ AuditEvent : references
    KnowledgeDocument o|--o{ AuditEvent : references
    OrganizationAgentConfig o|--o{ AuditEvent : references
    OrganizationToolPolicy o|--o{ AuditEvent : references
    SupportRequest o|--o{ AuditEvent : references
    AgentRun o|--o{ AuditEvent : references
    ApprovalRequest o|--o{ AuditEvent : references
    ToolExecution o|--o{ AuditEvent : references

    RequestMessage ||--o{ ResponseFeedback : receives
    OrganizationMembership ||--o{ ResponseFeedback : submits
    Organization ||--o{ ResponseFeedback : scopes
    Organization ||--o{ EvaluationRun : owns
    OrganizationAgentConfig o|--o{ EvaluationRun : pins_optional_config
    OrganizationMembership o|--o{ EvaluationRun : initiates
    EvaluationRun ||--o{ EvaluationResult : has_results
    AgentRun ||--o{ EvaluationResult : evaluates
    Organization ||--o{ EvaluationResult : scopes
```

`AuditEvent.actor_service_key` identifies a controlled service actor and is not a separate entity or credential. For `EvaluationResult`, organization linkage to both `EvaluationRun` and `AgentRun` is required. If `EvaluationRun` pins an agent configuration, each associated result must reference an `AgentRun` matching the exact definition and configuration version; if it does not pin a configuration, each result must preserve the exact configuration of its evaluated `AgentRun`. This is a logical/application-level integrity rule, not a claim that MariaDB constraints enforce it. Mermaid cardinalities do not replace the actor/scope checks, all-null/all-present rules, and composite-key rules below.

## 7. Organization, Identity, and Lifecycle

### Organization

Tenant root entity with PK `organization_id UUID`; unique canonical `organization_key` (1–100 lowercase ASCII slug bytes); `display_name`; `status`; `created_at`, `updated_at` (`DATETIME(6)` UTC). Status values are `ACTIVE`, `SUSPENDED`, and `CLOSED`. Allowed transitions: `ACTIVE` to `SUSPENDED` or `CLOSED`; `SUSPENDED` to `ACTIVE` or `CLOSED`; `CLOSED` is terminal.

### IdentityPrincipal

Platform-global identity with PK `identity_principal_id UUID`; status `ACTIVE` or `DISABLED`; optional `disabled_at`; `created_at`, `updated_at` (`DATETIME(6)` UTC). It has no organization ownership, stores no credentials, and owns linked external identities while holding membership episodes across multiple organizations. Transitions: `ACTIVE` to `DISABLED`; `DISABLED` to `ACTIVE`. Disabling a principal does not rewrite membership history.

### ExternalIdentity

Verified external identity issued by a trusted OIDC identity provider linked to one immutable principal: PK `external_identity_id UUID`; immutable FK `identity_principal_id`; configured exact OIDC `issuer` (VARBINARY(480) UTF-8) and opaque, case-sensitive `subject` (VARBINARY(255) ASCII); required `verified_at` and `linked_at`, optional `unlinked_at`; `created_at`, `updated_at`. A row is `LINKED` while `unlinked_at` is null and `UNLINKED` while `unlinked_at` is non-null. Full `(issuer, subject)` uniqueness applies globally across all rows regardless of link state.

The stored `(issuer, subject)` pair and its principal binding are immutable. Unlinking retains the row and its unique pair; re-linking is permitted only after fresh provider verification and only to the same immutable principal, updating the existing row's link state rather than creating a duplicate row or reassigning the pair. Email equality is never sufficient to link accounts. Linking, unlinking, recovery, and provider migration require verified control, attribution, and audit evidence; account recovery remains outside this persistence slice.

### OrganizationMembership

Organization-scoped association episode between one principal and one organization: PK `membership_id UUID`; required `organization_id` and `identity_principal_id`; status `PENDING`, `ACTIVE`, `SUSPENDED`, or `REVOKED`; `invited_at`, `activated_at`, `revoked_at`, `created_at`, and `updated_at`. It exposes composite alternate key `(organization_id, membership_id)`. A revoked episode is terminal and retained for history; rejoining creates a new membership episode with a new UUID. At most one non-revoked membership episode is permitted per principal/organization pair.

### First-Slice Lifecycle Transition Table

| Entity | Allowed transitions |
|---|---|
| `Organization` | `ACTIVE` to `SUSPENDED` or `CLOSED`; `SUSPENDED` to `ACTIVE` or `CLOSED`; `CLOSED` is terminal. |
| `IdentityPrincipal` | `ACTIVE` to `DISABLED`; `DISABLED` to `ACTIVE`. |
| `ExternalIdentity` | `LINKED` to `UNLINKED`; `UNLINKED` to `LINKED` only after fresh provider verification and only for the same immutable principal. The issuer, subject, and principal binding never changes. |
| `OrganizationMembership` | `PENDING` to `ACTIVE` or `REVOKED`; `ACTIVE` to `SUSPENDED` or `REVOKED`; `SUSPENDED` to `ACTIVE` or `REVOKED`; `REVOKED` is terminal. A rejoin after revocation creates a new episode with a new UUID. |

Creation in the initial state is permitted. All state transitions are enforced by application logic; database status checks constrain permitted tokens but do not by themselves enforce transition history. Tenant access strictly requires an `ACTIVE` principal, `ACTIVE` organization, `LINKED` external identity for authentication, and `ACTIVE` membership. No first-slice entity may be hard-deleted; identity and membership foreign keys use restrictive/no-action deletion without cascading deletion.

## 8. RBAC and Membership Grants

### Role

Tenant-scoped role definition: PK `role_id UUID`; required `organization_id`; `role_key`, display name, optional description, status, `created_at`, `updated_at`. Unique key `(organization_id, role_key)` and composite alternate key `(organization_id, role_id)`.

### PermissionCatalog

Platform-controlled vocabulary of stable, bounded ASCII `permission_key` values with description and status. A permission code represents an authorization verb/resource capability; it is not an authorization engine.

### MembershipRole

Organization-scoped role-assignment grant episode attached to a membership: PK `membership_role_id UUID`; `organization_id`, `membership_id`, `role_id`, status, `granted_at`, `granted_by_membership_id`, optional `revoked_at` and `revoked_by_membership_id`. Composite alternate key `(organization_id, membership_role_id)`; same-organization composite FKs to assignee, role, grantor, and revoker memberships. Revocation retains the row with timestamp and actor attribution; a re-grant creates a new episode with a new UUID.

### RolePermission

Organization-scoped permission-grant episode for a role and global permission code: PK `role_permission_id UUID`; `organization_id`, `role_id`, `permission_key`, status, `granted_at`, `granted_by_membership_id`, optional `revoked_at` and `revoked_by_membership_id`. Composite alternate key `(organization_id, role_permission_id)`; same-organization composite FKs to role and grantor/revoker memberships; FK to global `PermissionCatalog`. A re-grant receives a new episode ID.

### RBAC Model and Grant Enforcement

- **Default-deny, allow-only:** An operation is authorized only by an applicable active membership and an explicit allow grant; absent an explicit allow, access is denied. Do not model explicit deny grants.
- **Current effective assignments:** A role assignment is effective only when its row is active and not revoked, the membership and role are active, and the global principal is active. A role-permission grant is effective only when its grant row, role, and global permission catalog entry are active. Revocation in one organization does not affect another membership of the same principal.
- **No partial-index assumption:** Historical grant episodes preclude a simple all-history unique constraint on `(organization_id, membership_id, role_id)` or `(organization_id, role_id, permission_key)`, while MariaDB partial-index behavior must not be assumed. The rule of at most one effective grant per target tuple is a logical requirement. A recommended portable enforcement baseline is a serialized application transaction checking the tuple before grant or re-grant; a MariaDB generated-key uniqueness design is an alternative requiring target physical testing. Neither physical implementation is selected here.

## 9. Support Requests and Messages

### SupportRequest

Tenant-owned internal IT support request and authoritative request outcome: PK `request_id UUID`; required `organization_id` and `requester_membership_id`; optional `assigned_to_membership_id`; title, untrusted description, status, `created_at`, `updated_at`, optional `resolved_at`, SHA-256 idempotency-key hash and request fingerprint, and optimistic row version. Composite FKs `(organization_id, requester_membership_id)` and optional `(organization_id, assigned_to_membership_id)` to `OrganizationMembership`; composite alternate key `(organization_id, request_id)`. A single assignee is an active same-organization membership; queues and external ticket assignment are not modeled.

### RequestMessage

Ordered append-only conversation record for a support request: PK `message_id UUID`; `organization_id`, `request_id`; nullable `author_membership_id` (null only for system/AI authors); author kind (`MEMBERSHIP`, `SYSTEM`, `AI`); message kind (`CLARIFICATION`, `RESPONSE`, `INTERNAL_NOTE`); body text; `created_at`; optional SHA-256 idempotency-key hash and request fingerprint. Composite FK `(organization_id, request_id)` to `SupportRequest`; composite FK `(organization_id, author_membership_id)` to `OrganizationMembership` when present. Human API authorship is derived from the active organization context; internal notes are only visible to organization-scoped readers.

Support request statuses are `OPEN`, `IN_PROGRESS`, `ANSWERED`, `ESCALATED`, `AWAITING_APPROVAL`, `REJECTED`, `FAILED`, and `CLOSED`. The application enforces the transition matrix in the canonical reconciliation; user APIs only allow escalation, authorized analyst progress, and marking a request answered after a response exists. Status checks constrain vocabulary but do not enforce transition history. Messages and requests use newest-first keyset pagination with a stable unique-ID tie-breaker. AI-generated text is untrusted model output and cannot mutate authoritative request, approval, or execution status. No external service-desk ticket identifier, connector, or live external lifecycle is modeled.

## 10. Knowledge and Citations

### KnowledgeDocument

Tenant-owned curated source metadata, lifecycle, and access mode: PK `document_id UUID`; `organization_id`; optional `curated_by_membership_id`; document key/revision, title, optional source reference/content hash, access mode (`ORGANIZATION_WIDE` or `RESTRICTED`), status (`DRAFT`, `ACTIVE`, `ARCHIVED`), `created_at`, `updated_at`, and `row_version`. Composite FK `(organization_id, curated_by_membership_id)` to `OrganizationMembership` when curator is present; composite alternate key `(organization_id, document_id)`; unique key `(organization_id, document_key, revision)`. Registration creates a draft; successful chunk ingestion atomically stores chunks, hashes content, and marks it active. Only active documents can be read/retrieved; archive is terminal, and content changes require a new revision. `access_mode` is the audience/classification boundary; no additional sensitivity taxonomy is defined.

### KnowledgeChunk

Tenant-owned, ordered searchable text segment of a document: PK `chunk_id UUID`; `organization_id`, `document_id`, positive `chunk_number`, content text, SHA-256 content hash, and `created_at`. Composite FK `(organization_id, document_id)` to `KnowledgeDocument`; unique key `(organization_id, document_id, chunk_number)`; composite alternate key `(organization_id, chunk_id)`. Text is chunked at 2,000 Unicode code points with a 200-code-point overlap. No embedding column or vector index is selected.

### KnowledgeDocumentRoleGrant

Historical grant episode for a role's access to a restricted document: PK `document_role_grant_id UUID`; `organization_id`, `document_id`, `role_id`, status, `granted_at`, `granted_by_membership_id`, optional `revoked_at`, `revoked_by_membership_id`. Composite alternate key `(organization_id, document_role_grant_id)`; same-organization composite FKs to document, role, grantor, and revoker. Each re-grant creates a new episode ID.

### KnowledgeDocumentUserGrant

Historical grant episode for a membership's direct access to a restricted document: PK `document_user_grant_id UUID`; `organization_id`, `document_id`, `membership_id`, status, `granted_at`, `granted_by_membership_id`, optional `revoked_at`, `revoked_by_membership_id`. Composite alternate key `(organization_id, document_user_grant_id)`; same-organization composite FKs to document, recipient membership, grantor, and revoker. Each re-grant creates a new episode ID.

### MessageSource

Normalized citation mapping from a response message to an eligible knowledge chunk: Composite PK `(organization_id, message_id, chunk_id)`; `source_rank`, `created_at`. Composite FKs to same-organization `RequestMessage` `(organization_id, message_id)` and `KnowledgeChunk` `(organization_id, chunk_id)`; unique key `(organization_id, message_id, source_rank)`.

### Knowledge Retrieval Authorization Requirements

The implemented access modes are organization-wide or restricted. Organization-wide visibility still requires the caller's explicit knowledge operation permission. Restricted access is additive through active direct-membership or role grants, and role grants require a currently active same-organization role assignment. Grant episodes preserve grantor/revoker membership and time; re-grant creates a new episode. Every read/retrieval revalidates current membership, role assignments, document lifecycle/access mode, grant status, and permission policy. A revoked grant, historical grant, or past citation is never lasting authorization.

The ingestion API accepts curated plain text only. Registration, content chunking, chunk persistence, SHA-256 fingerprinting, and transition from `DRAFT` to `ACTIVE` are one transaction; failed ingestion leaves the document in `DRAFT` for retry. The status endpoint exposes the stored lifecycle/processing state to document managers. `KnowledgeChunker` and `KnowledgeCandidateRetriever` provide replaceable chunking and retrieval boundaries; `KnowledgeEmbeddingGenerator` defines a provider-neutral vector-generation contract without an implementation. The current bounded retrieval uses relational phrase matching. Long-term lexical/vector technology and external search services remain unresolved; no provider integration or vector index is implemented.

## 11. Agent Catalog and Runs

### AgentDefinition

Platform-controlled, versioned workflow catalog entry: PK `agent_definition_id UUID`; agent key, version, status, optional bounded non-secret default configuration, `created_at`, `updated_at`. Unique key `(agent_key, version)`. It is a platform-wide catalog entry containing no tenant data and is not an authorization principal.

### OrganizationAgentConfig

Tenant-scoped immutable enablement and configuration revision for a global catalog entry: Composite PK `(organization_id, agent_definition_id, config_version)`. FK to `Organization`, FK `agent_definition_id` to global `AgentDefinition`, optional composite FK `(organization_id, configured_by_membership_id)` to configurator membership; enabled flag, optional bounded overrides, `created_at`. Any configuration change, including disablement, creates a new configuration version.

### AgentRun

One bounded workflow run for one tenant request and exact configuration revision: PK `agent_run_id UUID`; `organization_id`, `request_id`, `requested_by_membership_id`, `agent_definition_id`, `config_version`, correlation ID, status, optional idempotency-key hash/result metadata, start/completion times, row version. Composite FKs to `SupportRequest` `(organization_id, request_id)`, `OrganizationMembership` `(organization_id, requested_by_membership_id)`, and exactly `(organization_id, agent_definition_id, config_version)` in `OrganizationAgentConfig`. The composite configuration FK prevents selecting another organization's configuration or mismatching its definition and configuration version. Composite alternate key `(organization_id, agent_run_id, request_id, agent_definition_id, config_version)` supports exact provenance references.

### AgentEvent

Ordered, minimized event within an agent run: Composite PK `(organization_id, agent_run_id, sequence_number)`; event type, optional outcome/duration/metadata, occurrence time (`occurred_at`). Composite FK `(organization_id, agent_run_id)` to `AgentRun`. Append-oriented workflow evidence.

The split model between global catalog and tenant configuration revisions is the recommended logical architecture; it avoids dual-scope nullable `organization_id` catalogs. These recommendations remain logical behaviors for review and do not silently convert into approved physical schema decisions.

## 12. Tool Policy, Approval, and Execution

### ToolDefinition

Platform-controlled, versioned allow-list catalog entry for a constrained simulated action: PK `tool_definition_id UUID`; tool key, version, status, bounded input schema, `simulated_only` flag, `created_at`, `updated_at`. Unique key `(tool_key, version)`. Every enabled MVP action remains simulated-only; no live external enterprise action is implemented.

### OrganizationToolPolicy

Tenant-scoped immutable enablement and policy revision for a global catalog tool: Composite PK `(organization_id, tool_definition_id, policy_version)`. FK to `Organization`, FK to global `ToolDefinition`, optional composite FK `(organization_id, configured_by_membership_id)` to configurator membership; enabled and approval-required flags, `created_at`. Every enabled MVP action requires human approval. A policy change creates a new policy version.

### ApprovalRequest

Proposal snapshot and human decision for one request and one exact tool-policy revision: PK `approval_id UUID`; required `organization_id`, required `request_id`; optional originating run provenance `(organization_id, agent_run_id, request_id, agent_definition_id, config_version)` referencing `AgentRun` alternate key; `tool_definition_id`, `policy_version`; composite FKs to requester membership `(organization_id, requested_by_membership_id)`, optional reviewer membership `(organization_id, decided_by_membership_id)`, and `(organization_id, tool_definition_id, policy_version)` in `OrganizationToolPolicy`. Proposed action, proposal fingerprint, minimized policy context, decision status, requested/decided/expiry times, row version. `organization_id` and `request_id` are always required. Only `agent_run_id`, `agent_definition_id`, and `config_version` form the optional provenance group; it must be all null or all present. The composite alternate key `(organization_id, approval_id, request_id, tool_definition_id, policy_version)` supports exact approval-to-execution linkage. The optional five-column run-provenance foreign key references the AgentRun alternate key `(organization_id, agent_run_id, request_id, agent_definition_id, config_version)`.

### ToolExecution

One logical, approval-bound simulation and its authoritative outcome: PK `execution_id UUID`; `organization_id`, `approval_id`, `request_id`, `tool_definition_id`, `policy_version`, `executed_by_membership_id`, correlation ID, status, optional minimized result metadata, start/completion times. Composite FK `(organization_id, approval_id, request_id, tool_definition_id, policy_version)` to the exact `ApprovalRequest` alternate key; composite FKs to same-organization request `(organization_id, request_id)`, exact tool-policy version `(organization_id, tool_definition_id, policy_version)`, and executor membership `(organization_id, executed_by_membership_id)`. Composite alternate key `(organization_id, execution_id)`. Unique constraint `(organization_id, approval_id)` enforces at most one logical execution per approval.

### ToolExecutionAttempt

Append-oriented record of each bounded invocation attempt: Composite PK `(organization_id, execution_id, attempt_number)`; composite FK `(organization_id, execution_id)` to `ToolExecution(organization_id, execution_id)`. Outcome, start/completion times, optional error code, and minimized result metadata. An ambiguous attempt remains unknown until resolved; it is not success and must not be blindly retried. Attempt history is tracked in separate child records, not an `attempt_count` column.

All execution remains simulation-only and proposal-bound. Approvals are one-time, expiring, and bound to the exact proposal snapshot. Execution-time authorization and policy revalidation remain strictly required regardless of stored approval state.

## 13. AuditEvent and Actor Scope

`AuditEvent` is an attributable, correlated, minimized record of material tenant or platform activity. It has PK `audit_event_id UUID`; required `scope_kind` (`TENANT` or `PLATFORM`); nullable `organization_id` (required for tenant scope, null for platform scope); required `actor_kind` (`MEMBERSHIP`, `IDENTITY_PRINCIPAL`, or `SERVICE`); nullable actor references `actor_membership_id`, `actor_identity_principal_id`, and `actor_service_key`; event type, outcome, correlation ID, occurrence time (`occurred_at`), minimized metadata; and optional typed references to tenant resources and grant episodes.

### AuditEvent Scope and Actor-Kind Integrity Matrix

| Scope | Actor kind | Required actor reference | Must be null |
|---|---|---|---|
| `TENANT` | `MEMBERSHIP` | `organization_id`, `actor_membership_id` referencing `OrganizationMembership(organization_id, membership_id)` | `actor_identity_principal_id`, `actor_service_key` |
| `PLATFORM` | `IDENTITY_PRINCIPAL` | `actor_identity_principal_id` referencing global `IdentityPrincipal(identity_principal_id)` | `organization_id`, `actor_membership_id`, `actor_service_key` |
| `TENANT` or `PLATFORM` | `SERVICE` | `actor_service_key` from server-controlled service allow-list; `organization_id` present only for tenant-scoped service activity | `actor_membership_id`, `actor_identity_principal_id` |

`scope_kind` and `actor_kind` are strictly required. Exactly one actor reference is populated; all other combinations are rejected. The service key is a bounded non-secret logical identifier resolved against server-controlled configuration, not client input or credentials.

### Optional Typed Resource References

Optional references to tenant entities or grant episodes (such as `membership_role_id`, `role_permission_id`, `document_role_grant_id`, `document_user_grant_id`) must follow same-organization composite FK rules: `(organization_id, episode_id)` referencing the target entity's `(organization_id, episode_id)` alternate key. Optional composite FK tuples require all-null or all-present components. These integrity rules are logical application requirements; this document does not claim that database checks already enforce them.

Audit, agent-event, and execution-attempt records are append-oriented in the logical model. Append-only audit immutability is not database-enforced; historical broad DML privileges (`UPDATE`, `DELETE`) were reported in `DATABASE_SETUP.md` but not re-verified, and such privileges cannot enforce append-only behavior. Critical approval/execution success must not be reported when required audit persistence fails.

## 14. Optional Feedback and Evaluation

These entities are explicitly optional and outside the initial MVP persistence scope:

- `ResponseFeedback`: Optional user evaluation of an AI response: PK `feedback_id UUID`; `organization_id UUID`, `request_id UUID`, `message_id UUID`, `submitted_by_membership_id UUID`; composite FK `(organization_id, submitted_by_membership_id)` to `OrganizationMembership`; bounded rating; optional minimized comment; `created_at`. Composite FKs to same-organization message and request. User feedback is never an authorization, approval, or ground-truth signal.
- `EvaluationRun`: Controlled evaluation batch metadata: PK `evaluation_run_id UUID`; `organization_id UUID`; optional composite FK `(organization_id, initiated_by_membership_id)` to `OrganizationMembership`; optional pinned agent configuration tuple `(organization_id, agent_definition_id, config_version)` referencing the exact composite key of `OrganizationAgentConfig`; dataset version/reference, status, start/completion times.
- `EvaluationResult`: Minimized per-case evaluation result: PK `evaluation_result_id UUID`; `organization_id`; composite FK `(organization_id, evaluation_run_id)` to `EvaluationRun`; composite FK and exact configuration provenance `(organization_id, agent_run_id, request_id, agent_definition_id, config_version)` to `AgentRun`; case key, expected/observed codes, pass flag, optional score/metrics, evaluation time (`evaluated_at`). The result, evaluation run, and agent run must share the same organization. If the evaluation run pins a configuration, the result's agent run must match that exact `agent_definition_id` and `config_version`; otherwise, the result must preserve the exact configuration of its evaluated agent run. This consistency is a logical/application-level integrity rule and is not enforced by MariaDB constraints.

No dataset registry, training corpus, model registry, or customer-data fine-tuning entities are proposed. The product scope excludes model training and fine-tuning on customer data. A dataset reference on an optional evaluation record is not a dataset registry.

## 15. Entity Status and Optionality

The selected lifecycle vocabularies and supported first-slice knowledge states are:

| Entity | States |
|---|---|
| `Organization` | `ACTIVE`, `SUSPENDED`, `CLOSED` |
| `IdentityPrincipal` | `ACTIVE`, `DISABLED` |
| `ExternalIdentity` | `LINKED` (null `unlinked_at`), `UNLINKED` (non-null `unlinked_at`) |
| `OrganizationMembership` | `PENDING`, `ACTIVE`, `SUSPENDED`, `REVOKED` |
| `KnowledgeDocument` | `DRAFT`, `ACTIVE`, `ARCHIVED` |
| `KnowledgeDocumentRoleGrant`, `KnowledgeDocumentUserGrant` | `ACTIVE`, `REVOKED` |
| `AgentRun` | `PENDING`, `RUNNING`, `COMPLETED`, `FAILED` |

The identity lifecycle transitions, terminal states, and timestamps are defined in Section 7; knowledge lifecycle and grant behavior are defined in Section 10. `AgentRun` follows `PENDING -> RUNNING -> COMPLETED|FAILED`; only a failed run may retry, using the same idempotency key and pinned configuration, with at most two attempts. A matching request may recover a `RUNNING` attempt only when its latest start is at least 30 seconds old. Other entities' lifecycle vocabularies and transitions remain open decisions.

### All-Null or All-Present Requirements for Optional Composite FKs

MariaDB/InnoDB does not check composite foreign keys if any child column is `NULL`. For optional composite foreign keys—such as optional author on `RequestMessage`, optional curator on `KnowledgeDocument`, optional configurator memberships, and optional typed audit references—the logical integrity requirement is that the referenced tuple must be either entirely null or entirely present. `ApprovalRequest` is narrower: `organization_id` and `request_id` are always required, while only `agent_run_id`, `agent_definition_id`, and `config_version` form the optional all-null/all-present provenance group. These logical integrity requirements are enforced by application validation; they are not necessarily implemented database constraints.

## 16. Logical Attributes, Types, and Keys

This inventory states logical attributes, key shapes, and relationships. Timestamps are UTC instants represented as `DATETIME(6)` when physically mapped. UUIDs use physical `BINARY(16)` canonical octets. String vocabularies use bounded values validated by the application. MariaDB constraints and indexes outside the first slice remain subject to physical testing.

| Entity | Key and principal attributes |
|---|---|
| `Organization` | PK `organization_id UUID`; unique `organization_key VARBINARY(100)` (lowercase ASCII slug); `display_name VARCHAR`; `status VARCHAR` (`ACTIVE`, `SUSPENDED`, `CLOSED`); `created_at`, `updated_at DATETIME(6)` UTC. |
| `IdentityPrincipal` | PK `identity_principal_id UUID`; `status VARCHAR` (`ACTIVE`, `DISABLED`); optional `disabled_at DATETIME(6)`; `created_at`, `updated_at DATETIME(6)` UTC. |
| `ExternalIdentity` | PK `external_identity_id UUID`; immutable FK `identity_principal_id UUID`; `issuer VARBINARY(480)` (strict UTF-8); `subject VARBINARY(255)` (exact ASCII); `verified_at`, `linked_at DATETIME(6)`, optional `unlinked_at DATETIME(6)`; `created_at`, `updated_at DATETIME(6)`; global unique `(issuer, subject)`. |
| `OrganizationMembership` | PK `membership_id UUID`; required FKs `organization_id UUID`, `identity_principal_id UUID`; `status VARCHAR` (`PENDING`, `ACTIVE`, `SUSPENDED`, `REVOKED`); optional `invited_at`, `activated_at`, `revoked_at DATETIME(6)`; `created_at`, `updated_at DATETIME(6)`; composite alternate key `(organization_id, membership_id)`. Unique `(organization_id, generated_live_principal_id)` for at most one non-revoked episode. |
| `Role` | PK `role_id UUID`; `organization_id UUID`; `role_key VARCHAR`; display name; optional description; `status VARCHAR`; `created_at`, `updated_at DATETIME(6)`; unique `(organization_id, role_key)` and composite alternate key `(organization_id, role_id)`. |
| `PermissionCatalog` | PK bounded ASCII `permission_key VARCHAR`; description; `status VARCHAR`. |
| `MembershipRole` | PK `membership_role_id UUID`; `organization_id UUID`, `membership_id UUID`, `role_id UUID`; `status VARCHAR`; `granted_at DATETIME(6)`, composite FK `(organization_id, granted_by_membership_id)`; optional `revoked_at DATETIME(6)`, composite FK `(organization_id, revoked_by_membership_id)`; composite alternate key `(organization_id, membership_role_id)`. Same-org composite FKs to assignee and role. |
| `RolePermission` | PK `role_permission_id UUID`; `organization_id UUID`, `role_id UUID`, global `permission_key VARCHAR`; `status VARCHAR`; `granted_at DATETIME(6)`, composite FK `(organization_id, granted_by_membership_id)`; optional `revoked_at DATETIME(6)`, composite FK `(organization_id, revoked_by_membership_id)`; composite alternate key `(organization_id, role_permission_id)`. |
| `SupportRequest` | PK `request_id UUID`; required `organization_id UUID`, `requester_membership_id UUID`; optional same-org `assigned_to_membership_id UUID`; title; untrusted description; `status VARCHAR`; `created_at`, `updated_at DATETIME(6)`; optional `resolved_at DATETIME(6)`; required SHA-256 `idempotency_key_hash` and `request_fingerprint`; `row_version BIGINT`; composite alternate key `(organization_id, request_id)`. Unique `(organization_id, requester_membership_id, idempotency_key_hash)` makes creation retries actor-scoped. |
| `RequestMessage` | PK `message_id UUID`; `organization_id UUID`, `request_id UUID`; composite FK `(organization_id, request_id)`; optional composite FK `(organization_id, author_membership_id)` (null for system/AI); author kind (`MEMBERSHIP`, `SYSTEM`, `AI`); message kind (`CLARIFICATION`, `RESPONSE`, `INTERNAL_NOTE`); body text; `created_at DATETIME(6)`; optional SHA-256 `idempotency_key_hash` and `request_fingerprint`; unique `(organization_id, author_membership_id, idempotency_key_hash)` for human API retry reconciliation. |
| `KnowledgeDocument` | PK `document_id UUID`; `organization_id UUID`; optional composite FK `(organization_id, curated_by_membership_id)`; `document_key VARCHAR(100)`, `revision INTEGER`; title; optional source reference/content hash; `access_mode VARCHAR(32)` (`ORGANIZATION_WIDE`, `RESTRICTED`); `status VARCHAR(16)` (`DRAFT`, `ACTIVE`, `ARCHIVED`); `row_version BIGINT`; timestamps; composite alternate key `(organization_id, document_id)`; unique `(organization_id, document_key, revision)`. |
| `KnowledgeChunk` | PK `chunk_id UUID`; `organization_id UUID`, `document_id UUID`; composite FK `(organization_id, document_id)`; positive `chunk_number INTEGER`; content text and SHA-256 content hash; `created_at DATETIME(6)`; composite alternate key `(organization_id, chunk_id)`; unique `(organization_id, document_id, chunk_number)`. |
| `KnowledgeDocumentRoleGrant` | PK `document_role_grant_id UUID`; `organization_id UUID`, `document_id UUID`, `role_id UUID`; `status VARCHAR`; `granted_at DATETIME(6)`, composite FK `(organization_id, granted_by_membership_id)`; optional `revoked_at DATETIME(6)`, composite FK `(organization_id, revoked_by_membership_id)`; composite alternate key `(organization_id, document_role_grant_id)`. Same-org composite FKs to document and role. Grant changes lock the document row to serialize active grant/re-grant operations. |
| `KnowledgeDocumentUserGrant` | PK `document_user_grant_id UUID`; `organization_id UUID`, `document_id UUID`, `membership_id UUID`; `status VARCHAR`; `granted_at DATETIME(6)`, composite FK `(organization_id, granted_by_membership_id)`; optional `revoked_at DATETIME(6)`, composite FK `(organization_id, revoked_by_membership_id)`; composite alternate key `(organization_id, document_user_grant_id)`. Same-org composite FKs to document and recipient membership. Grant changes lock the document row to serialize active grant/re-grant operations. |
| `MessageSource` | Composite PK `(organization_id, message_id, chunk_id)`; `source_rank INTEGER`; `created_at DATETIME(6)`; composite FKs to same-org `RequestMessage` `(organization_id, message_id)` and `KnowledgeChunk` `(organization_id, chunk_id)`; unique `(organization_id, message_id, source_rank)`. |
| `AgentDefinition` | PK `agent_definition_id UUID`; `agent_key VARCHAR`, `version VARCHAR`, `status VARCHAR`; optional bounded non-secret default configuration; `created_at`, `updated_at DATETIME(6)`; unique `(agent_key, version)`. |
| `OrganizationAgentConfig` | Composite PK `(organization_id, agent_definition_id, config_version)`; enabled flag; optional bounded overrides; optional composite FK `(organization_id, configured_by_membership_id)`; `created_at DATETIME(6)`. FK to `Organization`, FK to global `AgentDefinition`. |
| `AgentRun` | PK `agent_run_id UUID`; `organization_id UUID`, `request_id UUID`, `requested_by_membership_id UUID`, `agent_definition_id UUID`, `config_version INTEGER`; correlation ID; `status VARCHAR` (`PENDING`, `RUNNING`, `COMPLETED`, `FAILED`); required idempotency-key hash and request fingerprint; structured result metadata; optional `result_message_id UUID`; start/completion times; row version. Composite FKs to `SupportRequest`, `OrganizationMembership`, exactly `(organization_id, agent_definition_id, config_version)` in `OrganizationAgentConfig`, and `(organization_id, result_message_id, request_id)` in `RequestMessage`. A completed run has result metadata and a response message; a non-completed run has neither. Alternate key `(organization_id, agent_run_id, request_id, agent_definition_id, config_version)`. V5 proposes these fields/constraints but has not been applied. |
| `AgentEvent` | Composite PK `(organization_id, agent_run_id, sequence_number)`; composite FK `(organization_id, agent_run_id)` to `AgentRun`; event type; optional outcome/duration/metadata; `occurred_at DATETIME(6)`. |
| `ToolDefinition` | PK `tool_definition_id UUID`; `tool_key VARCHAR`, `version VARCHAR`, `status VARCHAR`; bounded input schema; `simulated_only BOOLEAN`; `created_at`, `updated_at DATETIME(6)`; unique `(tool_key, version)`. |
| `OrganizationToolPolicy` | Composite PK `(organization_id, tool_definition_id, policy_version)`; enabled and approval-required flags; optional composite FK `(organization_id, configured_by_membership_id)`; `created_at DATETIME(6)`. FK to `Organization`, FK to global `ToolDefinition`. |
| `ApprovalRequest` | PK `approval_id UUID`; `organization_id UUID` and `request_id UUID` are required; `agent_run_id UUID`, `agent_definition_id UUID`, and `config_version INTEGER` are the only optional provenance columns and must be all `NULL` or all present; `tool_definition_id UUID`, `policy_version INTEGER`; composite FKs to requester membership `(organization_id, requested_by_membership_id)`, optional reviewer membership `(organization_id, decided_by_membership_id)`, and `(organization_id, tool_definition_id, policy_version)` in `OrganizationToolPolicy`. Proposed action, fingerprint, policy context, decision status, requested/decided/expiry times, row version. The five-column composite FK `(organization_id, agent_run_id, request_id, agent_definition_id, config_version)` remains unchanged and references `AgentRun`. Composite alternate key `(organization_id, approval_id, request_id, tool_definition_id, policy_version)` preserves the exact approval-to-execution tuple. |
| `ToolExecution` | PK `execution_id UUID`; `organization_id UUID`, `approval_id UUID`, `request_id UUID`, `tool_definition_id UUID`, `policy_version INTEGER`, `executed_by_membership_id UUID`; correlation ID; `status VARCHAR`; optional minimized result metadata; start/completion times. Composite FK `(organization_id, approval_id, request_id, tool_definition_id, policy_version)` to `ApprovalRequest` alternate key; FKs to same-org request, exact tool policy revision, and executor membership. Alternate key `(organization_id, execution_id)`; unique `(organization_id, approval_id)`. |
| `ToolExecutionAttempt` | Composite PK `(organization_id, execution_id, attempt_number)`; composite FK `(organization_id, execution_id)` to `ToolExecution(organization_id, execution_id)`; outcome; start/completion times; optional error code and minimized result metadata. |
| `AuditEvent` | PK `audit_event_id UUID`; required `scope_kind` (`TENANT`, `PLATFORM`); nullable `organization_id UUID`; required `actor_kind` (`MEMBERSHIP`, `IDENTITY_PRINCIPAL`, `SERVICE`); nullable actor references; event type, outcome, correlation ID, `occurred_at DATETIME(6)`, minimized metadata; optional typed tenant resource and grant-episode references using same-org composite FKs `(organization_id, episode_id)`. |
| `ResponseFeedback` *(optional)* | PK `feedback_id UUID`; `organization_id UUID`, `request_id UUID`, `message_id UUID`, `submitted_by_membership_id UUID`; composite FK `(organization_id, submitted_by_membership_id)` to `OrganizationMembership`; composite FKs to same-organization request and message; bounded rating; optional minimized comment; `created_at DATETIME(6)`. |
| `EvaluationRun` *(optional)* | PK `evaluation_run_id UUID`; `organization_id UUID`; optional composite FK `(organization_id, initiated_by_membership_id)` to `OrganizationMembership`; optional pinned agent configuration tuple `(organization_id, agent_definition_id, config_version)` referencing the exact composite key of `OrganizationAgentConfig`; dataset version/reference; `status VARCHAR`; start/completion times. |
| `EvaluationResult` *(optional)* | PK `evaluation_result_id UUID`; `organization_id UUID`; composite FK `(organization_id, evaluation_run_id)` to `EvaluationRun`; composite FK and exact configuration provenance `(organization_id, agent_run_id, request_id, agent_definition_id, config_version)` to `AgentRun`; case key; expected/observed codes; pass flag; optional score/metrics; `evaluated_at DATETIME(6)`. The result must share `organization_id` with both linked rows. If the run pins a configuration, its associated results must evaluate matching exact definition/configuration; otherwise, each result must preserve its evaluated agent run's exact configuration. This is a logical/application-level rule, not MariaDB constraint enforcement. |

Do not infer unspecified field sizes, status vocabularies, physical types, or index requirements for entities outside V1. Consult the canonical reconciliation inventory for their key and relationship semantics.

## 17. Primary and Foreign Key Strategy

- **Binary UUIDs:** Use the same `BINARY(16)` canonical UUID octet order and SQL type for every UUID primary and foreign key without byte swapping.
- **Tenant scoping:** Every tenant-owned row has a required `organization_id` FK to `Organization`. Tenant-owned parents expose composite alternate keys `(organization_id, entity_id)`; child tables reference both columns in composite foreign keys.
- **Tenant actors:** Tenant actors use same-organization membership references `(organization_id, membership_id)`, never global principal IDs. `IdentityPrincipal` is appropriate for global/platform identity only. A membership from organization A cannot be attached to a tenant record in organization B.
- **External identity link:** `ExternalIdentity.identity_principal_id` is a global FK to `IdentityPrincipal`. The full exact byte pair `(issuer, subject)` is globally unique regardless of link status; email is never an identity key.
- **Membership uniqueness:** `OrganizationMembership` uses `generated_live_principal_id BINARY(16) GENERATED ALWAYS AS (CASE WHEN status = 'REVOKED' THEN NULL ELSE identity_principal_id END) STORED` and unique key `(organization_id, generated_live_principal_id)` to enforce at most one non-revoked episode per principal/organization pair while retaining historical revoked episodes. This is encoded in V1; MariaDB runtime behavior remains unverified.
- **Grant episode history:** `MembershipRole`, `RolePermission`, `KnowledgeDocumentRoleGrant`, and `KnowledgeDocumentUserGrant` use stable UUID assignment/grant IDs and composite alternate keys `(organization_id, episode_id)`. Each grant is one lifecycle episode with status, grantor, and timestamp. Revocation preserves the row with revoker and timestamp; re-grant creates a new episode with a new UUID.
- **Audit references:** Audit references to grant episodes use typed episode IDs together with `organization_id`, referencing the target entity's `(organization_id, episode_id)` alternate key.
- **No partial-index assumption:** The logical requirement is at most one effective grant per target tuple. Do not assume MariaDB partial-index behavior. Recommended portable enforcement is a serialized application transaction checking the tuple before grant or re-grant; a MariaDB generated-key uniqueness design is an alternative requiring target testing. Neither is selected here.
- **Exact provenance tuples:**
  - `OrganizationAgentConfig`: `(organization_id, agent_definition_id, config_version)`
  - `AgentRun`: Composite FK to exact config `(organization_id, agent_definition_id, config_version)` and alternate key `(organization_id, agent_run_id, request_id, agent_definition_id, config_version)`
  - `OrganizationToolPolicy`: `(organization_id, tool_definition_id, policy_version)`
  - `ApprovalRequest`: Composite FK to exact tool policy revision `(organization_id, tool_definition_id, policy_version)`, optional five-column run provenance `(organization_id, agent_run_id, request_id, agent_definition_id, config_version)`, and alternate key `(organization_id, approval_id, request_id, tool_definition_id, policy_version)`. `organization_id` and `request_id` are required; only `agent_run_id`, `agent_definition_id`, and `config_version` form the all-null/all-present group.
  - `ToolExecution`: Composite FK `(organization_id, approval_id, request_id, tool_definition_id, policy_version)` to approval alternate key; FKs to same-org request and tool policy revision; unique `(organization_id, approval_id)` for at most one logical execution per approval
  - `ToolExecutionAttempt`: Composite PK `(organization_id, execution_id, attempt_number)` and composite FK `(organization_id, execution_id)` to `ToolExecution`
- **All-null or all-present tuples:** Optional composite FK tuples require all-null or all-present components because MariaDB/InnoDB does not check composite FKs if any child component is NULL. For `ApprovalRequest`, this rule applies only to `agent_run_id`, `agent_definition_id`, and `config_version`; `organization_id` and `request_id` remain required. These are logical integrity requirements, not necessarily implemented database constraints.
- **Deletion restrictions:** Restrictive/no-action deletion and no cascading deletion apply to the first-slice entities; hard deletion is prohibited in this slice. Broader deletion/retention decisions remain separate operational policies.

## 18. Relationships and Cardinality

- **Identity and organization:** One global `IdentityPrincipal` may link multiple `ExternalIdentity` records and hold multiple `OrganizationMembership` episodes across different organizations. One `Organization` admits many `OrganizationMembership` episodes. A membership belongs to exactly one organization and one principal.
- **RBAC:** One organization defines many `Role` records. Memberships receive role-assignment episodes via `MembershipRole`. Roles receive permission-grant episodes via `RolePermission` for global `PermissionCatalog` keys.
- **Support:** One organization owns many `SupportRequest` records. Each request contains ordered `RequestMessage` records. An author membership is an optional same-organization reference (null for system/AI).
- **Knowledge:** One organization owns many `KnowledgeDocument` records, each curated by an optional same-organization membership. Each document contains ordered `KnowledgeChunk` segments. Restricted documents have grant episodes via `KnowledgeDocumentRoleGrant` (to roles) and `KnowledgeDocumentUserGrant` (to memberships). Response messages cite chunks through `MessageSource`.
- **Agents:** Global `AgentDefinition` entries are configured per organization via `OrganizationAgentConfig` revisions. A config revision is selected by `AgentRun` records associated with a tenant request and requester membership. Each run emits ordered `AgentEvent` records.
- **Simulated tools and execution:** Global `ToolDefinition` entries have organization policy revisions via `OrganizationToolPolicy`. An `ApprovalRequest` references an exact tool-policy revision, request, and optional run provenance. An approval has zero or one logical `ToolExecution` (`ApprovalRequest ||--o| ToolExecution`). Each execution has ordered `ToolExecutionAttempt` records (`ToolExecution ||--o{ ToolExecutionAttempt`).
- **Audit:** An `AuditEvent` is scoped to `TENANT` or `PLATFORM`. The actor-kind matrix strictly constrains whether a same-organization membership, platform global principal, or controlled service key is referenced. Exactly one actor reference is populated. Optional typed resource references use same-organization composite FKs.
- **Optional evaluation:** Optional `ResponseFeedback` relates to a request message; optional `EvaluationRun` and `EvaluationResult` share required organization linkage with `AgentRun`. Pinned runs require exact matching definition/configuration on every associated result, while unpinned runs preserve each result's exact evaluated `AgentRun` configuration. This is a logical/application-level rule, not MariaDB constraint enforcement.

## 19. Organization Isolation

1. **Server-derived context:** Derive organization context strictly from trusted server-side identity, never from client request fields, model output, or document content.
2. **Authorization enforcement:** Apply organization and resource authorization to all tenant queries and writes; UUID possession does not authorize access.
3. **Composite tenant keys:** Use composite tenant-aware foreign keys `(organization_id, parent_id)` and actor keys `(organization_id, membership_id)`. Database referential integrity complements but does not replace application authorization.
4. **Active gates:** Tenant access strictly requires an `ACTIVE` principal, `ACTIVE` organization, `LINKED` verified external identity for authentication, and `ACTIVE` organization membership.
5. **Knowledge revalidation:** Apply current membership, role, document access mode, grant episodes, and permission policy checks before knowledge content reaches the AI service/model; revalidate access before displaying historical citations. Relevance is not authorization.
6. **Cross-tenant independence:** A principal's membership, role, or revocation in one organization grants nothing in another organization.
7. **Cross-tenant testing:** Test cross-organization substitutions and access denial when implementation expands beyond the first slice.

## 20. Indexing Strategy

The exact V1 keys and indexes are recorded in `V1__create_identity_foundation.sql` and the migration strategy. Outside V1, index recommendations remain logical candidates, not verified or workload-tested implementations:

- **Composite FK targets:** Preserve unique keys that are targets of composite tenant FKs and indexes supporting FK lookups.
- **Tenant-leading indexes:** Lead tenant access indexes with `organization_id`; evaluate request/status/time, document/chunk, membership/role, correlation, approval expiry, audit, and grant reverse-lookup patterns against representative query plans.
- **Full-value unique keys:** Preserve full-value unique `(issuer, subject)` with no prefix or hash and exact byte comparison. The budgeted 751-byte record size is a design calculation, not a MariaDB runtime verification.
- **No partial indexes:** Do not assume MariaDB partial-index support. Historical active-grant uniqueness outside membership requires a separately selected and tested MariaDB-compatible strategy.
- **No vector index:** Do not add a vector index in MariaDB under the current unresolved retrieval decision. No other performance claim is implied.

## 21. Knowledge Retrieval Strategy

The current application provides bounded relational phrase matching as an initial, replaceable retrieval implementation. This does not select a long-term retrieval product. ADR-0008's separate vector database, managed vector-search service, and broader non-vector alternatives remain unevaluated; no embedding schema, vector index, or external provider is implemented.

Regardless of retrieval technology, preserve relational document/chunk identifiers, organization scope, lifecycle, access metadata, grant relations, and validated source citations:

- **Pre-model filtering:** Filter candidates for organization scope and current user permissions before returning content to the AI service/model.
- **Citation revalidation:** Recheck current membership, role, document access, grants, and permission policy before citations are displayed. A historical grant or citation is never lasting authorization.
- **Relevance is not permission:** Similarity rank or lexical match score is not authorization or proof of access.

## 22. Integrity Constraints

- **Tenant scope:** Enforce tenant scope through required `organization_id` foreign keys and composite parent/actor relationships.
- **Identifier precision:** Preserve exact UUID canonical bytes and the first-slice variable-byte representations; reject malformed or oversized inputs rather than normalize or truncate.
- **Status checks:** First-slice status checks constrain allowed tokens; transition rules remain application logic. `CLOSED` organizations and `REVOKED` membership episodes are terminal.
- **Membership uniqueness:** The generated membership key permits multiple revoked rows but at most one pending, active, or suspended row per organization/principal pair.
- **External identity immutability:** External identity issuer/subject pair and principal binding are immutable; unique `(issuer, subject)` applies regardless of link state. Never link by email.
- **Catalog separation:** Global catalogs and tenant configuration/policy revisions remain separate. Agent runs and approvals bind to exact revisions.
- **Simulated execution:** Tool execution remains simulation-only and proposal-bound. At most one logical execution per approval. Keep attempt records separate from logical executions.
- **Audit integrity:** Audit actor and scope combinations and optional tuple all-null/all-present rules are logical requirements; explain that logical integrity requirements are not necessarily implemented database constraints.
- **Slice scope:** V1 contains first-slice constraints only. No not-yet-built entity constraint is implied by this summary.

## 23. Retention and Deletion

- **No retention periods selected:** Specific retention periods for audit, runs, executions, attempts, and messages require separate policy approval.
- **Prohibited deletion:** No hard deletion or cascading deletion is allowed for `Organization`, `IdentityPrincipal`, `ExternalIdentity`, or `OrganizationMembership`; use lifecycle states and restrictive/no-action foreign keys.
- **Unresolved policies:** Retention, archival, deletion, anonymization, and legal-hold policies for other entities remain unresolved and require separate approval. Define provider retention and backup/restore procedures separately before processing real employee data.
- **Evidence preservation:** Historical grant, approval, execution, attempt, and audit evidence must not be silently erased or rewritten.

## 24. Security

- **Deterministic authority:** Spring Boot deterministic authorization is authoritative. Database IDs, FK presence, role labels, AI content, source citations, approval states, or catalog membership alone do not authorize access.
- **Secret exclusion:** Never store passwords, credentials, signing keys, provider secrets, full prompt texts, or hidden model reasoning in these records.
- **Untrusted content:** Treat request, message, knowledge, model output, proposal, and feedback content as sensitive and untrusted; minimize and validate persisted content.
- **Execution revalidation:** Revalidate active identity, organization, membership, access, reviewer/executor policy, exact proposal, policy revision, schema, and expiry before every simulated effect.
- **Audit boundaries:** Scope audit reads; minimize event metadata. Do not claim immutable or append-only audit protection from privileged database users. Historical broad DML grants were reported but not re-verified.
- **Environment disclaimer:** MariaDB, XAMPP, and phpMyAdmin are local development tools, not evidence of production readiness or operational safeguards.

## 25. Transaction Consistency

Support request/message writes, assignment, and allowed status changes are implemented with database transactions and tenant-scoped lookups. Support request/message creation uses idempotency fingerprints; status and assignment changes use optimistic version checks. Knowledge registration, content chunking, chunk persistence, content hashing, and activation commit atomically; grant/revocation changes preserve actor/time history. The following cross-domain requirements remain logical design rather than implemented workflows:

- **Support/knowledge audit evidence:** Application hooks now record selected support request/message and knowledge document/chunk/retrieval/grant operations. Identity-link/disable, membership, and RBAC mutation events remain unavailable because their mutation APIs do not exist; verify the new hooks and V6 mappings before relying on them.
- **Audit immutability and scope:** JPA callbacks reject ordinary ORM update/delete, but no database privilege-level immutability or external immutable sink is established. Tenant audit reads require `audit:read`; platform events have no read API.
- **External AI calls:** Keep external AI/provider calls outside long-running database transactions; persist bounded run and event records separately and never treat model output as policy.
- **Citation persistence:** Persist response messages and validated source links consistently; a stored citation is not lasting permission.
- **Proposal binding:** Bind approval to exact immutable proposal and policy revisions. Serialize, lock, or version-check concurrent state transitions according to future implementation design.
- **Execution outcomes:** Record logical execution and attempt outcomes; avoid blind retries on unknown results. Report success only after confirmed outcome and required audit persistence.
- **Cross-domain operational strategy:** Validate transaction isolation, failure recovery, and audit persistence for the future AI, approval, and execution workflows before implementing those entities.

## 26. Logical Data Flow

1. Resolve the verified external identity to an active global principal; revalidate the active organization membership selected through the authenticated server-side session.
2. **Implemented:** authorize and persist a tenant-scoped `SupportRequest` with requester membership attribution; authorized operations include bounded status changes and optional same-organization assignment.
3. **Implemented:** persist and retrieve tenant-scoped `RequestMessage` records with membership-derived authorship, visibility rules, bounded pagination, and idempotency.
4. **Implemented:** register tenant-scoped knowledge metadata, atomically ingest curated text into ordered chunks, and search only active documents visible under the current membership's access mode, grants, and operation permission.
5. **Future workflow:** pass only authorized retrieval results to FastAPI/LangGraph; validate returned citations and persist eligible source links in `MessageSource`.
6. **Future workflow:** select the tenant's approved `OrganizationAgentConfig`; record an `AgentRun` pinned to that exact configuration revision and `SupportRequest`.
7. **Future workflow:** if a simulated action is proposed, bind `ApprovalRequest` to the exact request, optional run provenance, tool definition, and organization tool-policy revision.
8. **Future workflow:** an authorized membership reviews the exact proposal. Revalidate current authority and policy before any simulation.
9. **Future workflow:** record `ToolExecution`, separate `ToolExecutionAttempt` records, authoritative outcome, and required `AuditEvent`; no live external integration is authorized. Optional `ResponseFeedback` or evaluation records remain separate from authorization and operational outcomes.

Only the request, message, and knowledge operations marked implemented are delivered by the current backend milestone. The AI, citation-writing, and action workflows remain unimplemented.

## 27. Future Enhancements and Open Decisions

### Future Enhancements Requiring Separate Approval

- Optional organization-level role, knowledge, and action administration.
- Optional caching only after tenant-safe keying and permission/source invalidation are designed.
- Archival, partitioning, and additional query indexes only after volume, retention, and measured workload justify them.
- A retrieval technology only after quality, tenant/permission filtering, freshness, privacy, latency, cost, and operational evaluation.
- Additional entities only for specific approved requirements. No training, fine-tuning, model registry, or live external integration is implied.

### Unresolved Decisions

1. **External identity operations beyond the first slice:** Exact issuer and subject comparison, immutable pair/principal binding, and same-principal-only re-linking after fresh verification are selected for the first slice. Account recovery, attribution/audit implementation, provider migration, and recovery from issuer or subject changes require separate policy; never auto-link by email or silently reassign a pair.
2. **Membership operations beyond the first slice:** First-slice states, transitions, terminal revocation, and new-record rejoin semantics are selected in Section 7. Audit implementation and any broader invitation/recovery workflow remain outside this persistence slice.
3. **Historical assignment/grant uniqueness (unresolved enforcement decision):** Preventing duplicate active role, permission, and document grants remains a separate unresolved enforcement decision. Confirm stable grant-episode row lifecycle and audit retention. Choose a MariaDB-compatible way to prevent duplicate active role/permission/document grants (serialized application transaction is the current recommendation; any MariaDB-compatible alternative, such as a physical generated-key uniqueness design, remains unapproved until tested and selected). Do not assume partial-index support. This is strictly distinct from organization membership uniqueness: do not imply that the membership generated-key decision and grant-episode enforcement are the same decision.
4. **Permission policy:** Approve the permission-code vocabulary, role-to-permission semantics, default-deny allow-only enforcement, and whether role/action administration is enabled.
5. **Knowledge ACL semantics:** Confirm additive role/membership grants for restricted access, grant/revocation rules, curator capabilities, and permission-revocation freshness. Choose retrieval separately; vector, external service, and lexical alternatives remain unresolved.
6. **Definition catalog scope:** Confirm the recommended global-only `AgentDefinition`/`ToolDefinition` catalogs with immutable tenant config/policy revisions, or specify an approved alternative and exact global-versus-tenant reference rule.
7. **Request and workflow lifecycle:** Choose create/analysis sync or async behavior, initial/intermediate/final status vocabularies, legal transitions, actor rules, optimistic concurrency, and relationship between AI result, authoritative request status, approval, and execution.
8. **Approval and action controls:** Confirm one-time, expiring, proposal-bound semantics and decide expiry duration, invalidation rules, exact simulated tool allow-list and schema ownership, proposal fingerprint canonicalization, idempotency retention, and ambiguous-outcome recovery.
9. **Audit actor policy:** Confirm the controlled service-key registry and retention/access policy. Enforce scope/actor combinations in application logic and decide if/how to add tested MariaDB checks. Current local privileges do not enforce append-only audit behavior.
10. **Optional data:** Feedback and evaluation persistence remain outside the initial MVP persistence scope; decide later whether to enable them, define scales, dataset provenance, and retention. This does not approve customer-data training.
11. **MariaDB physical mapping:** UUID, organization-key, issuer/subject byte representations, and exact unique-index definitions for the first slice are selected in Sections 4 and 7. Organization membership uniqueness uses the already-selected first-slice generated live-principal key (`generated_live_principal_id`) and must not be reopened as an unresolved architecture choice. Verify UUID and key round trips, unique-index/trailing-byte behavior, the generated membership uniqueness key, strict SQL mode, and InnoDB page-size compatibility on MariaDB 10.11.16 before applying DDL. Also validate UTC `DATETIME(6)`, foreign keys, and status checks.
12. **Deletion and operations:** Hard deletion is prohibited for the first slice; use lifecycle state and restrictive/no-action foreign keys without cascading history removal. Broader retention, archival, backup/restore, and migration ownership remain separate operational decisions. Preserve `ddl-auto: none`.

For decisions already selected for the first slice—including UUID/byte mappings, lifecycle transitions, exact identity keys, and organization membership uniqueness (`generated_live_principal_id`)—consult the canonical reconciliation and migration strategy. Do not reopen them here as unresolved design choices. Runtime behavior and MariaDB target compatibility still require verification before applying DDL. In contrast, historical assignment/grant uniqueness across roles, permissions, and documents remains a separate unresolved enforcement decision.
