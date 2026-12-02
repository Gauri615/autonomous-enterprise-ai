# Evaluation Deployment Runbook

This runbook applies only to the optional, unverified Compose package. It does not authorize applying migrations, using real employee data, or exposing the stack to a shared network.

## Preconditions

1. Use a disposable or explicitly approved evaluation environment.
2. Confirm an authorized operator has reviewed V1–V6 and supplied an initialized compatible MariaDB schema. Compose does not apply migrations.
3. Provision secrets and a valid `ai-service` TLS certificate through an approved mechanism; do not place real secrets in tracked files.
4. Confirm outbound network rules for OIDC and, only if explicitly approved, the LLM provider.
5. Keep `WEB_BIND_ADDRESS=127.0.0.1` unless a separately reviewed TLS/reverse-proxy boundary is in place.

## Start and inspect

From `deployment`, start the selected service set with the required Compose file(s). Use the base `compose.yaml` alone unless OIDC or OpenAI is separately approved. The optional overrides are `compose.oidc.yaml` and `compose.openai.yaml`.

Use `docker compose ps` to inspect health. Liveness/readiness do not prove schema completeness, authorization policy correctness, or provider availability. The API readiness group checks application readiness and database connectivity; it does not run migrations. The API does not wait for the optional AI service. Its container liveness probe is separate from `/health/ready`, which returns `503` while the LLM provider is disabled or unconfigured; confirm provider readiness independently before enabling analysis.

The web/API, API/AI, and API/database links use separate internal networks. Only the API is attached to all three; the web container cannot directly reach AI or MariaDB. The API's outbound network is not destination-restricted by Compose, so enforce OIDC and provider egress rules outside this package.

For diagnosis, inspect only the smallest relevant service log slice. Logs must not be copied to public systems or shared without review; never log or display secret values, session cookies, authorization headers, prompts, retrieved document contents, or raw tool inputs.

## Stop and recovery

- Stop services using the normal Compose stop operation. Do not remove the named MariaDB volume as a troubleshooting shortcut.
- On suspected credential disclosure, stop the affected service, follow the approved secret-rotation process, and review access logs/audit events. Rotating a token or certificate may require coordinated Java/Python configuration updates.
- On schema or migration problems, stop feature use and follow the database migration strategy with an authorized database operator. Do not modify the schema manually as an ad hoc recovery.
- On suspected cross-tenant disclosure, provider exposure, or unauthorized simulated execution, disable the affected capability, preserve minimal evidence, and escalate through the organization's incident process.
- Use the backup/restore guide for recovery. Restore to an isolated target first; do not overwrite or delete the original volume until recovery has been confirmed and approved.

## Exit checklist

- Stop the stack without deleting persistent data.
- Securely retain only necessary logs and audit evidence under the approved retention policy.
- Revoke temporary credentials and remove temporary secret files using the approved secret lifecycle.
- Record image/configuration revisions and unresolved issues without including secret material.

No operational monitoring, alerting, incident response service, or production kill switch is supplied by this repository.
