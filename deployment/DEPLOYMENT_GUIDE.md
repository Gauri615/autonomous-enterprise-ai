# Optional Container Evaluation Deployment

## Status and boundaries

This Compose package is an unverified evaluation configuration, not a production deployment or replacement for local XAMPP development. It contains the React/Nginx web client, Java API, Python AI service, and MariaDB 10.11.16. It does not expose database or AI ports to the host; the web port binds to `127.0.0.1` by default.

The package does not run Flyway, apply SQL migrations, or seed tenant roles, permissions, grants, or policies. Proposed migrations V1–V6 remain unapplied and no V7 is proposed. A compatible initialized schema is required before application feature requests can work. The `/actuator/health/readiness` probe confirms service/database connectivity, not that every required application table or migration is present.

Do not use real employee data, production secrets, or live enterprise integrations with this package. Docker images, Compose behavior, TLS, startup ordering, backups, and recovery have not been built or validated.

## Network and trust boundaries

- The browser reaches only the web service. Nginx proxies same-origin `/api`, `/oauth2`, and `/login` requests to Spring Boot.
- The web client and API share an internal `web_api` network. The API and AI service share a separate internal `api_ai` network. MariaDB is on its own internal `database` network. The API alone joins all three; the web client cannot directly reach AI or MariaDB, and AI has no network path to MariaDB. Neither port is published to the host.
- The Java API also joins an outbound bridge for configured OIDC discovery/token calls. Compose does not restrict destination hosts; enforce outbound policy outside Compose.
- The AI service has no outbound network in the base configuration. Apply `compose.openai.yaml` only when OpenAI is explicitly approved. This attaches the AI service to the outbound network but does not restrict destinations; use a firewall or controlled egress proxy.
- The internal AI connection uses HTTPS. Provide a server certificate valid for `ai-service`, its private key, and the issuing CA. Java keeps normal certificate-chain and hostname validation enabled.
- The web port defaults to `127.0.0.1:8088`. Change the bind address only after reviewing TLS termination, authentication, and network exposure.

Compose waits for MariaDB's health check before starting the API, and waits for API readiness before starting the web service. The AI image has an HTTPS liveness probe that validates its certificate chain; the API does not wait for AI startup because analysis is an optional capability. API readiness checks the API and database, not AI-provider readiness. The AI `/health/ready` endpoint reports `503` when its provider is not configured, which is expected with the default disabled provider. If analysis is enabled, verify AI/provider readiness separately; do not treat API readiness as proof that analysis is available.

## Secrets and local files

From `deployment`, make a private local `.env` file from `.env.example` and provision the referenced secret files through an approved secret mechanism. Do not commit `.env`, secret files, private keys, provider credentials, or real certificates. Compose file-backed secrets are mounted files, not a managed secrets vault; secure the host files and define rotation/access controls.

The base file expects these secret files:

| Environment variable | File purpose |
|---|---|
| `DB_PASSWORD_FILE` | MariaDB application-account password. |
| `DB_ROOT_PASSWORD_FILE` | MariaDB root password; restrict access to database operators. |
| `AI_SERVICE_TOKEN_FILE` | High-entropy shared Java/Python bearer token (at least 32 characters). |
| `AI_SERVICE_TLS_CERT_FILE` | TLS server certificate with `DNS:ai-service` in its SAN. |
| `AI_SERVICE_TLS_KEY_FILE` | Matching private key. |
| `AI_SERVICE_TRUST_CERT_FILE` | CA certificate used by Java and the AI health probe. |

Use the OIDC overlay only when a provider is configured and the registered callback/routing has been reviewed. The overlay mounts `OIDC_CLIENT_SECRET_FILE` as `OIDC_CLIENT_SECRET`. Use the OpenAI overlay only after provider data-handling approval; it mounts `LLM_API_KEY_FILE` and explicitly sets `LLM_PROVIDER=openai`.

The MariaDB initializer creates the fixed `autonomous_enterprise_ai` database and `aea_app` account. On a fresh data volume, `db-init/01-restrict-runtime-user.sql` reduces that account to SELECT/INSERT/UPDATE/DELETE on that database. This initialization script is not a Flyway migration and does not create application tables or tenant grants. MariaDB runs initialization files only when creating an empty data directory; it does not retroactively alter an existing volume.

## Database and migration gate

The Java application keeps `spring.jpa.hibernate.ddl-auto=none`; it cannot create or update tables. No migration service is included. Before using app features, an authorized operator must review the canonical model and V1–V6, validate the DDL against isolated MariaDB 10.11.16, and follow the approved migration and recovery process. Do not apply migrations to XAMPP or production as part of this package setup.

Keep the runtime user `aea_app` DML-only. Migration privileges and credentials must remain separate, outside the application container, and must not be added to the runtime secret set.

## Optional start procedure

Only proceed after an authorized operator has confirmed the test environment, secret files, certificates, and database schema. From this directory:

```powershell
Copy-Item .env.example .env
# Create/provision the referenced secret files using the approved secret mechanism.
docker compose up --build
```

For OIDC, include `-f compose.oidc.yaml` and provide its configured secret file. For an approved OpenAI configuration, include `-f compose.openai.yaml` and provide its API key file. Do not enable either overlay merely to make a health probe pass.

Use `docker compose ps` to inspect service health and the local web address configured by `WEB_BIND_ADDRESS` and `WEB_PORT`. Check logs only through an approved process; do not dump secret values or sensitive prompts. The images use unpinned dependency resolution for the frontend and Python service, so image contents are not reproducible from lockfiles.

## Validation and release limitations

No Compose build, image scan, service startup, health probe, browser/API exercise, TLS handshake, migration, or backup/restore test has been performed. Before any shared use, validate at least:

- Image dependency pinning, provenance, vulnerability scanning, and non-root runtime behavior.
- Allowed outbound destinations for OIDC and any approved LLM provider.
- TLS names, chain, rotation, and private-key file permissions.
- Fresh and existing volume behavior, DML-only app permissions, migration sequencing, and data recovery.
- Authentication/session cookie policy, CSRF, tenant isolation, service secrets, and operational monitoring.
- Backup restore to an isolated environment and incident/credential-rotation procedures.

The deployment topology, secrets management, egress restrictions, monitoring, retention, and recovery ownership remain open.
