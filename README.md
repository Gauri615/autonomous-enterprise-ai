# Autonomous Enterprise AI System

**Intelligent AI Agents. Connected Enterprise. Autonomous Operations.**

## Product Vision

Make enterprise work safer and more effective by combining capable AI agents with clear policies, human control, and evidence of what happened. This is a commercial-oriented, MNC-focused product prototype—not an unrestricted automation platform or a production-ready service.

## First Use Case: AI IT Support Agent

The first workflow helps employees resolve routine IT questions using permission-eligible knowledge, clearly attributed sources, and escalation when evidence is insufficient. Where an allow-listed simulated action is relevant, the system can prepare a proposal for human review; it does not connect to or change live enterprise systems.

## Main Capabilities

- Employee IT support conversations and request tracking.
- Knowledge-grounded answers with source attribution, uncertainty, and suggestions distinguished from verified information.
- Organization- and user-permission-filtered knowledge retrieval.
- Bounded AI-agent workflows for classification, retrieval, response composition, and action proposals.
- Deterministic backend policy and authorization checks.
- Mandatory authorized human approval and execution-time revalidation for enabled simulated actions.
- Escalation and feedback paths.
- Correlated audit records for important requests, policy decisions, approvals, and simulated outcomes.

## High-Level Architecture

```text
React + TypeScript web app
          |
          v
Java + Spring Boot business API
  | authorization, tenant scope,
  | approvals, audit, simulation gate
  +-----------------------> MariaDB 10.11.16
  |
  +---- bounded internal API ----> Python + FastAPI AI service
                                     |
                                     +--> LangGraph workflows
                                     +--> OpenAI adapter (disabled by default)
                                     +--> prefiltered Java retrieval context
```

Spring Boot is the authoritative business and authorization boundary. Its synchronous support-analysis route retrieves knowledge under the user's active membership and sends only permission-filtered results to the bearer-protected FastAPI/LangGraph service. An optional OpenAI adapter is available but disabled by default. The AI service cannot grant access, approve actions, or directly execute tools. Long-term semantic/vector retrieval remains unresolved.

## Approved Technology Stack

| Area | Technology / status |
|---|---|
| Frontend | React, TypeScript, Tailwind CSS |
| Business backend | Java 25, Spring Boot 4.1.2, Spring Security, Spring Data JPA/Hibernate, Maven |
| AI service | Python, FastAPI |
| Agent orchestration | LangGraph |
| Primary database | MariaDB 10.11.16 |
| Local database environment | XAMPP; phpMyAdmin for management |
| Database name | `autonomous_enterprise_ai` |
| Initial knowledge retrieval | Permission-filtered relational phrase matching in Spring Boot |
| Long-term vector retrieval | Unresolved; no technology selected |
| LLM provider | Optional OpenAI adapter; deployment approval/data review still required |
| Redis | Optional; not currently required |
| Docker Compose | Optional, unverified evaluation packaging; not required for local development and not production-ready |

For database environment and verification details, see [Database Setup](docs/architecture/DATABASE_SETUP.md).

## Security Principles

- **Tenant isolation:** Resolve organization scope from trusted server-side context and enforce it throughout data access.
- **Permission-filtered retrieval:** Filter knowledge by organization and user permissions before content reaches the AI service or model.
- **Deterministic backend authorization:** Spring Boot makes authoritative access, policy, and execution decisions; AI output is untrusted.
- **Human control:** Require explicit authorized human approval for enabled simulated actions and revalidate policy immediately before execution.
- **Simulated-only execution:** No live enterprise-system side effects are in scope for the prototype.
- **Auditability:** Preserve attributable, organization-scoped records of material workflow and security decisions.
- **Data minimization:** Use synthetic/demo data unless the required data, privacy, and operational reviews approve otherwise.

## Current Development Status

The controlled AI support workflow, approval/simulated-tool framework, and React/TypeScript frontend are implemented in source. Milestone 11 adds tenant-scoped permission/member/history reads, correlation propagation, optional Java-to-Python TLS, health probes, and container packaging. These changes have not been built or runtime-verified. Proposed migrations V1–V6 remain unapplied; the additions require no schema change and no V7 is proposed.

Architecture readiness is conditional: OIDC, AI provider, tenant grants, and simulated actions require configuration/governance decisions. Membership/RBAC mutation APIs and platform audit reads are absent, so their corresponding audit coverage is not claimed. Real-data or shared deployment is not approved. Production readiness, compliance, and security certification are not claimed.

## Planned Development Phases

The phases follow the [Implementation Readiness Plan](docs/architecture/IMPLEMENTATION_READINESS_PLAN.md); they are dependency stages, not calendar commitments:

0. Consolidate tests/builds and validate the frontend/backend/AI integration.
1. Review V1–V6 and validate migrations against an isolated MariaDB 10.11.16 instance only after separate authorization; no migrations have been applied.
2. Resolve OIDC/provider, tenant policy/grant, audit governance, secrets, egress, backup/restore, and operational decisions.
3. Validate optional deployment packaging in an isolated environment; it does not replace XAMPP local development.
4. Consider shared or real-data deployment only after separate approvals, threat review, and operational evidence.

## Local Development Setup Status

MariaDB 10.11.16 through XAMPP is the selected local database setup, with phpMyAdmin as the management interface. The user reports that `autonomous_enterprise_ai` has been created and that the verification query was executed; its output was not provided, so the observed server version, selected database, table list, and schema have not been independently verified.

`localhost` is the provided host. Port `3306` is default/expected but remains unverified. The database username, credentials, application connection string, installed XAMPP version, and application connectivity are not recorded here. Do not put secrets in documentation or source control. Docker is optional and unverified; XAMPP remains the local database setup, and Redis is not currently required. See the [deployment guide](deployment/DEPLOYMENT_GUIDE.md), [operations runbook](deployment/RUNBOOK.md), and [backup/restore guide](deployment/BACKUP_RESTORE.md) for the optional Compose package and its limitations.

