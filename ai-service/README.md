# AI Service

The internal Python service provides a bounded FastAPI boundary and a finite LangGraph analysis graph. Spring Boot remains authoritative for authentication, membership context, tenant permissions, durable agent-run lifecycle, support-request state, audit, and every action decision. Python is request-scoped and does not persist workflow state.

## Current boundary

- `GET /health/live` is a liveness probe.
- `GET /health/ready` reports readiness. It returns `503` until both `AI_SERVICE_TOKEN` and an implemented LLM provider are configured.
- `POST /internal/v1/analysis` is the internal-only analysis contract. It requires `Authorization: Bearer <AI_SERVICE_TOKEN>`.
- Browser clients must not call this service directly. Keep it on a private interface. Optional direct HTTPS serving is available through the certificate/key settings below; certificate and hostname validation remains enabled at the Java caller.
- Spring Boot exposes `POST /api/v1/support-requests/{requestId}/analysis`. It resolves the user's active membership, checks the explicit analysis and support-read permissions, performs permission-filtered retrieval in its own service layer, then forwards only eligible result items to FastAPI. This service does not fetch from Java or access MariaDB.
- The request contains only `requestId`, `agentRunId`, an allow-listed `analysisMode`, the support question, a troubleshooting flag, and permission-filtered retrieval results. Organization IDs, membership IDs, user identities, permission claims, and action/tool instructions are rejected as unknown fields.

The response echoes the Java-created request/run IDs for correlation and returns an untrusted recommendation, decision reason, answer, suggestions, and only citations whose chunk IDs were present in the backend-supplied results. Java validates the response and revalidates citations against current permission-filtered visibility before atomically persisting its structured result, AI-authored response message, citation links, request outcome, completed run, and minimized lifecycle/audit events. Agent configuration/run persistence is represented by proposed V5, which remains unapplied. The Python service does not access MariaDB, update support requests, or invoke tools.

## Local setup

Use Python 3.12 or later. From this directory:

```powershell
py -3.12 -m venv .venv
.\.venv\Scripts\Activate.ps1
python -m pip install --upgrade pip
python -m pip install -e ".[dev]"
Copy-Item .env.example .env
```

Set a locally generated, unique `AI_SERVICE_TOKEN` of at least 32 characters in `.env`, then run:

```powershell
python -m app
```

The service binds to loopback by default. A deployment that exposes it to the Java API must restrict network access, configure TLS, set the same high-entropy service token on both sides, and prevent that token from reaching browser clients or logs. Do not commit `.env`.

For direct TLS, set both `AI_SERVICE_TLS_CERT_FILE` and `AI_SERVICE_TLS_KEY_FILE` to mounted PEM files; configure Java with `AI_SERVICE_URL=https://...` and `AI_SERVICE_TRUST_CERT` pointing to the appropriate CA certificate. Uvicorn presents the configured server certificate, while Java validates the certificate chain and hostname. Certificate issuance, key rotation, and an end-to-end TLS handshake are not verified. See the [deployment guide](../deployment/DEPLOYMENT_GUIDE.md).

## Environment variables

| Variable | Default | Purpose |
|---|---|---|
| `AI_SERVICE_HOST` | `127.0.0.1` | Local bind host. |
| `AI_SERVICE_PORT` | `8090` | Local bind port. |
| `AI_SERVICE_TOKEN` | Unset | Required bearer secret for internal routes; minimum 32 characters. |
| `AI_SERVICE_TOKEN_FILE` | Unset | Optional mounted secret file; used when `AI_SERVICE_TOKEN` is not set. |
| `AI_SERVICE_TLS_CERT_FILE` | Unset | Optional TLS server certificate path; must be configured together with the key. |
| `AI_SERVICE_TLS_KEY_FILE` | Unset | Optional TLS private key path; must be configured together with the certificate. |
| `AI_LOG_LEVEL` | `INFO` | Structured application log level. |
| `AI_WORKFLOW_TIMEOUT_SECONDS` | `8` | Overall graph deadline; maximum 10 seconds, within the SRS answer-path deadline. |
| `AI_LLM_TIMEOUT_SECONDS` | `6` | Provider call deadline; maximum 8 seconds and bounded by the overall graph deadline. |
| `AI_MAX_GRAPH_STEPS` | `8` | LangGraph recursion/step guard; range 3–16. |
| `AI_MAX_REQUEST_BYTES` | `524288` | Maximum buffered HTTP request body; range 1 KiB–2 MiB. |
| `LLM_PROVIDER` | `disabled` | `disabled` or `openai`. |
| `LLM_MODEL` | Unset | OpenAI model identifier; required to enable the adapter. |
| `LLM_API_KEY` | Unset | OpenAI API key; required to enable the adapter. Keep it in deployment secret configuration. |
| `LLM_MAX_RETRIES` | `1` | OpenAI SDK retry limit, from 0 to 2. |

The OpenAI adapter is available through the provider-neutral interface but is disabled by default. Set `LLM_PROVIDER=openai`, `LLM_MODEL`, and `LLM_API_KEY` to enable it. If credentials or model selection are missing, the provider remains disabled and analysis returns a safe `503`; readiness remains false. Provider output uses bounded JSON mode and a bounded completion token count. Provider errors, credentials, and prompt content are not logged or returned.

## Orchestration and safety

The graph has a typed, request-scoped state and a finite `classify → prepare → generate → validate` flow with no cycles, checkpointer, persistence, or tool node. A defined sensitive-request pattern list and empty-source gate deterministically return escalation; the pattern list is not comprehensive, and model-based uncertainty/conflict detection is probabilistic. It has overall and provider-call deadlines; cancellation is not swallowed. Model citations are checked against the exact Java retrieval results. User questions and knowledge chunks remain untrusted data; they cannot grant permissions, change authoritative state, or authorize tools.

The service has no database driver, direct filesystem/shell tool, external action integration, embedding provider, or vector database. OpenAI is an implemented adapter option, not approval to send real organizational data; provider terms, privacy, retention, region and organizational approval remain deployment gates.

An optional Docker image and Compose service are provided for controlled evaluation. The base Compose topology does not attach the AI service to an outbound network; `compose.openai.yaml` adds outbound connectivity when explicitly enabled. Compose does not restrict destination hosts, so an external egress policy is still required. Python dependency versions are not pinned by a lockfile, and the image has not been built or validated.
