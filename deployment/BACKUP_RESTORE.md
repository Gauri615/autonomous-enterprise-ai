# MariaDB Backup and Restore Guidance

## Scope and status

The optional Compose database uses a named Docker volume. This document describes a safe operator procedure; no backup or restore has been executed or validated. XAMPP remains the selected local development environment and has a separate backup process.

## Backup requirements

- Assign an authorized database operator and define retention, encryption, key custody, and restore objectives before storing non-synthetic data.
- Use MariaDB 10.11-compatible backup tooling and a transactionally consistent backup method. A raw copy of the active database volume is not a consistent backup.
- Prefer a logical dump or MariaDB's supported physical backup tool for the selected recovery requirement. Quiesce writes or use the tool's documented consistency controls.
- Supply database credentials through a protected client option file or secret mechanism. Do not put passwords in command arguments, shell history, environment dumps, or logs.
- Encrypt backup data before it leaves the protected host. Store encryption keys separately from the backup and database credentials.
- Include metadata needed to restore the database version, schema migration level, Compose/image versions, and non-secret configuration. Do not bundle `.env`, private keys, OIDC secrets, LLM keys, or the AI service token in an ordinary database backup.
- Keep backups access-controlled, integrity-checked, and covered by an approved retention/deletion policy.

## Restore requirements

1. Obtain approval and select an isolated recovery target with the same supported MariaDB major/minor version.
2. Verify backup integrity and acquire decryption material through the approved key process.
3. Restore to a new isolated database or volume; do not overwrite or delete the original data while recovery is unconfirmed.
4. Apply only the reviewed migration state required by the approved recovery plan. Migrations V1–V6 are currently unapplied in this repository; no V7 is proposed. This document does not authorize migration execution.
5. Verify database startup, table/constraint presence, runtime-account DML-only permissions, and application-level tenant boundaries before directing any user traffic.
6. Record restore evidence and obtain explicit approval before switching service traffic.

## Validation and ownership

Schedule restore exercises and document recovery time/data-loss objectives, responsible operators, encryption-key recovery, and failure escalation. None of these operational targets is selected here. The Compose package contains no automated backup service, retention job, encrypted backup store, or restore automation.
