CREATE TABLE agent_definitions (
    agent_definition_id BINARY(16) NOT NULL,
    agent_key VARCHAR(100) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    version VARCHAR(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    status VARCHAR(16) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    default_configuration JSON NOT NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    CONSTRAINT pk_agent_definitions PRIMARY KEY (agent_definition_id),
    CONSTRAINT uq_agent_definition_key_version UNIQUE (agent_key, version),
    CONSTRAINT ck_agent_definition_status CHECK (
        BINARY status IN (BINARY 'ACTIVE', BINARY 'INACTIVE')
    ),
    CONSTRAINT ck_agent_definition_config CHECK (JSON_VALID(default_configuration))
) ENGINE=InnoDB;

CREATE TABLE organization_agent_configs (
    organization_id BINARY(16) NOT NULL,
    agent_definition_id BINARY(16) NOT NULL,
    config_version INT NOT NULL,
    enabled BOOLEAN NOT NULL,
    overrides JSON,
    configured_by_membership_id BINARY(16),
    created_at DATETIME(6) NOT NULL,
    CONSTRAINT pk_organization_agent_configs
        PRIMARY KEY (organization_id, agent_definition_id, config_version),
    KEY ix_agent_config_latest (organization_id, agent_definition_id, config_version),
    KEY ix_agent_config_configurator (organization_id, configured_by_membership_id),
    CONSTRAINT fk_agent_config_organization
        FOREIGN KEY (organization_id)
        REFERENCES organizations (organization_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_agent_config_definition
        FOREIGN KEY (agent_definition_id)
        REFERENCES agent_definitions (agent_definition_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_agent_config_configurator
        FOREIGN KEY (organization_id, configured_by_membership_id)
        REFERENCES organization_memberships (organization_id, membership_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT ck_agent_config_version CHECK (config_version > 0),
    CONSTRAINT ck_agent_config_overrides CHECK (
        overrides IS NULL OR JSON_VALID(overrides)
    )
) ENGINE=InnoDB;

ALTER TABLE request_messages
    ADD CONSTRAINT uq_request_message_org_message_request
        UNIQUE (organization_id, message_id, request_id);

CREATE TABLE agent_runs (
    agent_run_id BINARY(16) NOT NULL,
    organization_id BINARY(16) NOT NULL,
    request_id BINARY(16) NOT NULL,
    requested_by_membership_id BINARY(16) NOT NULL,
    agent_definition_id BINARY(16) NOT NULL,
    config_version INT NOT NULL,
    correlation_id VARCHAR(128) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    status VARCHAR(16) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    idempotency_key_hash BINARY(32),
    request_fingerprint BINARY(32),
    result_metadata JSON,
    result_message_id BINARY(16),
    started_at DATETIME(6),
    completed_at DATETIME(6),
    row_version BIGINT NOT NULL DEFAULT 0,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    CONSTRAINT pk_agent_runs PRIMARY KEY (agent_run_id),
    CONSTRAINT uq_agent_run_org_id UNIQUE (organization_id, agent_run_id),
    CONSTRAINT uq_agent_run_provenance UNIQUE (
        organization_id, agent_run_id, request_id, agent_definition_id, config_version
    ),
    CONSTRAINT uq_agent_run_idempotency UNIQUE (
        organization_id, requested_by_membership_id, idempotency_key_hash
    ),
    CONSTRAINT uq_agent_run_result_message UNIQUE (organization_id, result_message_id),
    KEY ix_agent_run_request (organization_id, request_id, created_at, agent_run_id),
    KEY ix_agent_run_requester (organization_id, requested_by_membership_id, created_at),
    KEY ix_agent_run_configuration (organization_id, agent_definition_id, config_version),
    CONSTRAINT fk_agent_run_organization
        FOREIGN KEY (organization_id)
        REFERENCES organizations (organization_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_agent_run_request
        FOREIGN KEY (organization_id, request_id)
        REFERENCES support_requests (organization_id, request_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_agent_run_requester
        FOREIGN KEY (organization_id, requested_by_membership_id)
        REFERENCES organization_memberships (organization_id, membership_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_agent_run_configuration
        FOREIGN KEY (organization_id, agent_definition_id, config_version)
        REFERENCES organization_agent_configs (organization_id, agent_definition_id, config_version)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_agent_run_result_message
        FOREIGN KEY (organization_id, result_message_id, request_id)
        REFERENCES request_messages (organization_id, message_id, request_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT ck_agent_run_status CHECK (
        BINARY status IN (BINARY 'PENDING', BINARY 'RUNNING', BINARY 'COMPLETED', BINARY 'FAILED')
    ),
    CONSTRAINT ck_agent_run_idempotency_pair CHECK (
        (idempotency_key_hash IS NULL AND request_fingerprint IS NULL)
        OR (idempotency_key_hash IS NOT NULL AND request_fingerprint IS NOT NULL)
    ),
    CONSTRAINT ck_agent_run_result CHECK (
        (BINARY status = BINARY 'COMPLETED'
            AND result_metadata IS NOT NULL
            AND result_message_id IS NOT NULL
            AND JSON_VALID(result_metadata))
        OR (BINARY status <> BINARY 'COMPLETED'
            AND result_metadata IS NULL
            AND result_message_id IS NULL)
    ),
    CONSTRAINT ck_agent_run_times CHECK (
        (BINARY status = BINARY 'PENDING' AND started_at IS NULL AND completed_at IS NULL)
        OR (BINARY status = BINARY 'RUNNING' AND started_at IS NOT NULL AND completed_at IS NULL)
        OR (BINARY status IN (BINARY 'COMPLETED', BINARY 'FAILED')
            AND started_at IS NOT NULL
            AND completed_at IS NOT NULL
            AND completed_at >= started_at)
    ),
    CONSTRAINT ck_agent_run_config_version CHECK (config_version > 0)
) ENGINE=InnoDB;

CREATE TABLE agent_events (
    organization_id BINARY(16) NOT NULL,
    agent_run_id BINARY(16) NOT NULL,
    sequence_number INT NOT NULL,
    event_type VARCHAR(48) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    outcome VARCHAR(32) CHARACTER SET ascii COLLATE ascii_bin,
    duration_ms BIGINT,
    metadata JSON,
    occurred_at DATETIME(6) NOT NULL,
    CONSTRAINT pk_agent_events PRIMARY KEY (organization_id, agent_run_id, sequence_number),
    CONSTRAINT fk_agent_event_run
        FOREIGN KEY (organization_id, agent_run_id)
        REFERENCES agent_runs (organization_id, agent_run_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT ck_agent_event_sequence CHECK (sequence_number > 0),
    CONSTRAINT ck_agent_event_duration CHECK (duration_ms IS NULL OR duration_ms >= 0),
    CONSTRAINT ck_agent_event_metadata CHECK (metadata IS NULL OR JSON_VALID(metadata))
) ENGINE=InnoDB;

CREATE TABLE audit_events (
    audit_event_id BINARY(16) NOT NULL,
    scope_kind VARCHAR(16) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    organization_id BINARY(16),
    actor_kind VARCHAR(32) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    actor_membership_id BINARY(16),
    actor_identity_principal_id BINARY(16),
    actor_service_key VARCHAR(64) CHARACTER SET ascii COLLATE ascii_bin,
    event_type VARCHAR(100) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    outcome VARCHAR(16) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    correlation_id VARCHAR(128) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    occurred_at DATETIME(6) NOT NULL,
    metadata JSON,
    request_id BINARY(16),
    agent_run_id BINARY(16),
    agent_definition_id BINARY(16),
    config_version INT,
    CONSTRAINT pk_audit_events PRIMARY KEY (audit_event_id),
    KEY ix_audit_event_tenant_time (organization_id, occurred_at, audit_event_id),
    KEY ix_audit_event_request (organization_id, request_id, occurred_at),
    KEY ix_audit_event_run (organization_id, agent_run_id, occurred_at),
    CONSTRAINT fk_audit_event_organization
        FOREIGN KEY (organization_id)
        REFERENCES organizations (organization_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_audit_event_actor_membership
        FOREIGN KEY (organization_id, actor_membership_id)
        REFERENCES organization_memberships (organization_id, membership_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_audit_event_actor_principal
        FOREIGN KEY (actor_identity_principal_id)
        REFERENCES identity_principals (identity_principal_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_audit_event_request
        FOREIGN KEY (organization_id, request_id)
        REFERENCES support_requests (organization_id, request_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_audit_event_run
        FOREIGN KEY (organization_id, agent_run_id)
        REFERENCES agent_runs (organization_id, agent_run_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_audit_event_agent_config
        FOREIGN KEY (organization_id, agent_definition_id, config_version)
        REFERENCES organization_agent_configs (organization_id, agent_definition_id, config_version)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT ck_audit_event_scope_actor CHECK (
        (BINARY scope_kind = BINARY 'TENANT'
            AND BINARY actor_kind = BINARY 'MEMBERSHIP'
            AND organization_id IS NOT NULL
            AND actor_membership_id IS NOT NULL
            AND actor_identity_principal_id IS NULL
            AND actor_service_key IS NULL)
        OR (BINARY scope_kind = BINARY 'PLATFORM'
            AND BINARY actor_kind = BINARY 'IDENTITY_PRINCIPAL'
            AND organization_id IS NULL
            AND actor_membership_id IS NULL
            AND actor_identity_principal_id IS NOT NULL
            AND actor_service_key IS NULL)
        OR (BINARY actor_kind = BINARY 'SERVICE'
            AND actor_membership_id IS NULL
            AND actor_identity_principal_id IS NULL
            AND actor_service_key IS NOT NULL
            AND ((BINARY scope_kind = BINARY 'TENANT' AND organization_id IS NOT NULL)
                OR (BINARY scope_kind = BINARY 'PLATFORM' AND organization_id IS NULL)))
    ),
    CONSTRAINT ck_audit_event_configuration_pair CHECK (
        (agent_definition_id IS NULL AND config_version IS NULL)
        OR (agent_definition_id IS NOT NULL AND config_version IS NOT NULL AND config_version > 0)
    ),
    CONSTRAINT ck_audit_event_metadata CHECK (metadata IS NULL OR JSON_VALID(metadata)),
    CONSTRAINT ck_audit_event_scope CHECK (
        BINARY scope_kind IN (BINARY 'TENANT', BINARY 'PLATFORM')
    )
) ENGINE=InnoDB;

INSERT INTO agent_definitions (
    agent_definition_id,
    agent_key,
    version,
    status,
    default_configuration,
    created_at,
    updated_at
) VALUES (
    UNHEX('11111111111141118111111111111111'),
    'it-support',
    '1',
    'ACTIVE',
    '{"maxRetrievalResults":20,"allowTroubleshooting":false}',
    UTC_TIMESTAMP(6),
    UTC_TIMESTAMP(6)
);

INSERT INTO permission_catalog (permission_key, description, status)
VALUES (
    'agents:configure',
    'Create immutable organization-scoped agent configuration revisions.',
    'ACTIVE'
);
