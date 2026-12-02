CREATE TABLE tool_definitions (
    tool_definition_id BINARY(16) NOT NULL,
    tool_key VARCHAR(100) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    version VARCHAR(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    status VARCHAR(16) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    input_schema JSON NOT NULL,
    simulated_only BOOLEAN NOT NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    CONSTRAINT pk_tool_definitions PRIMARY KEY (tool_definition_id),
    CONSTRAINT uq_tool_definition_key_version UNIQUE (tool_key, version),
    CONSTRAINT ck_tool_definition_status CHECK (
        BINARY status IN (BINARY 'ACTIVE', BINARY 'INACTIVE')
    ),
    CONSTRAINT ck_tool_definition_simulated CHECK (simulated_only = TRUE),
    CONSTRAINT ck_tool_definition_schema CHECK (JSON_VALID(input_schema))
) ENGINE=InnoDB;

CREATE TABLE organization_tool_policies (
    organization_id BINARY(16) NOT NULL,
    tool_definition_id BINARY(16) NOT NULL,
    policy_version INT NOT NULL,
    enabled BOOLEAN NOT NULL,
    approval_required BOOLEAN NOT NULL,
    configured_by_membership_id BINARY(16),
    created_at DATETIME(6) NOT NULL,
    CONSTRAINT pk_organization_tool_policies
        PRIMARY KEY (organization_id, tool_definition_id, policy_version),
    KEY ix_tool_policy_latest (organization_id, tool_definition_id, policy_version),
    KEY ix_tool_policy_configurator (organization_id, configured_by_membership_id),
    CONSTRAINT fk_tool_policy_organization
        FOREIGN KEY (organization_id)
        REFERENCES organizations (organization_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_tool_policy_definition
        FOREIGN KEY (tool_definition_id)
        REFERENCES tool_definitions (tool_definition_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_tool_policy_configurator
        FOREIGN KEY (organization_id, configured_by_membership_id)
        REFERENCES organization_memberships (organization_id, membership_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT ck_tool_policy_version CHECK (policy_version > 0),
    CONSTRAINT ck_tool_policy_requires_approval CHECK (approval_required = TRUE)
) ENGINE=InnoDB;

CREATE TABLE approval_requests (
    approval_id BINARY(16) NOT NULL,
    organization_id BINARY(16) NOT NULL,
    request_id BINARY(16) NOT NULL,
    agent_run_id BINARY(16),
    agent_definition_id BINARY(16),
    config_version INT,
    tool_definition_id BINARY(16) NOT NULL,
    policy_version INT NOT NULL,
    requested_by_membership_id BINARY(16) NOT NULL,
    decided_by_membership_id BINARY(16),
    proposed_action JSON NOT NULL,
    proposal_fingerprint BINARY(32) NOT NULL,
    policy_context JSON NOT NULL,
    status VARCHAR(16) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    idempotency_key_hash BINARY(32) NOT NULL,
    request_fingerprint BINARY(32) NOT NULL,
    requested_at DATETIME(6) NOT NULL,
    decided_at DATETIME(6),
    expires_at DATETIME(6) NOT NULL,
    row_version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT pk_approval_requests PRIMARY KEY (approval_id),
    CONSTRAINT uq_approval_org_id UNIQUE (organization_id, approval_id),
    CONSTRAINT uq_approval_execution_binding UNIQUE (
        organization_id, approval_id, request_id, tool_definition_id, policy_version
    ),
    CONSTRAINT uq_approval_idempotency UNIQUE (
        organization_id, requested_by_membership_id, idempotency_key_hash
    ),
    KEY ix_approval_request_status (organization_id, request_id, status, requested_at),
    KEY ix_approval_requester (organization_id, requested_by_membership_id, requested_at),
    CONSTRAINT fk_approval_organization
        FOREIGN KEY (organization_id)
        REFERENCES organizations (organization_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_approval_request
        FOREIGN KEY (organization_id, request_id)
        REFERENCES support_requests (organization_id, request_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_approval_agent_run
        FOREIGN KEY (
            organization_id, agent_run_id, request_id, agent_definition_id, config_version
        )
        REFERENCES agent_runs (
            organization_id, agent_run_id, request_id, agent_definition_id, config_version
        )
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_approval_requester
        FOREIGN KEY (organization_id, requested_by_membership_id)
        REFERENCES organization_memberships (organization_id, membership_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_approval_decider
        FOREIGN KEY (organization_id, decided_by_membership_id)
        REFERENCES organization_memberships (organization_id, membership_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_approval_tool_policy
        FOREIGN KEY (organization_id, tool_definition_id, policy_version)
        REFERENCES organization_tool_policies (organization_id, tool_definition_id, policy_version)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT ck_approval_agent_provenance CHECK (
        (agent_run_id IS NULL AND agent_definition_id IS NULL AND config_version IS NULL)
        OR (agent_run_id IS NOT NULL AND agent_definition_id IS NOT NULL AND config_version > 0)
    ),
    CONSTRAINT ck_approval_status CHECK (
        BINARY status IN (BINARY 'PENDING', BINARY 'APPROVED', BINARY 'REJECTED', BINARY 'EXPIRED')
    ),
    CONSTRAINT ck_approval_decision CHECK (
        (BINARY status = BINARY 'PENDING'
            AND decided_by_membership_id IS NULL AND decided_at IS NULL)
        OR (BINARY status IN (BINARY 'APPROVED', BINARY 'REJECTED')
            AND decided_by_membership_id IS NOT NULL AND decided_at IS NOT NULL)
        OR (BINARY status = BINARY 'EXPIRED'
            AND ((decided_by_membership_id IS NULL AND decided_at IS NULL)
                OR (decided_by_membership_id IS NOT NULL AND decided_at IS NOT NULL)))
    ),
    CONSTRAINT ck_approval_times CHECK (
        expires_at > requested_at
        AND (decided_at IS NULL OR decided_at >= requested_at)
    ),
    CONSTRAINT ck_approval_json CHECK (
        JSON_VALID(proposed_action) AND JSON_VALID(policy_context)
    )
) ENGINE=InnoDB;

CREATE TABLE tool_executions (
    execution_id BINARY(16) NOT NULL,
    organization_id BINARY(16) NOT NULL,
    approval_id BINARY(16) NOT NULL,
    request_id BINARY(16) NOT NULL,
    tool_definition_id BINARY(16) NOT NULL,
    policy_version INT NOT NULL,
    executed_by_membership_id BINARY(16) NOT NULL,
    correlation_id VARCHAR(128) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    status VARCHAR(16) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    idempotency_key_hash BINARY(32) NOT NULL,
    request_fingerprint BINARY(32) NOT NULL,
    result_metadata JSON,
    started_at DATETIME(6) NOT NULL,
    completed_at DATETIME(6),
    row_version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT pk_tool_executions PRIMARY KEY (execution_id),
    CONSTRAINT uq_tool_execution_org_id UNIQUE (organization_id, execution_id),
    CONSTRAINT uq_tool_execution_approval UNIQUE (organization_id, approval_id),
    CONSTRAINT uq_tool_execution_idempotency UNIQUE (
        organization_id, executed_by_membership_id, idempotency_key_hash
    ),
    KEY ix_tool_execution_request (organization_id, request_id, started_at),
    CONSTRAINT fk_tool_execution_organization
        FOREIGN KEY (organization_id)
        REFERENCES organizations (organization_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_tool_execution_approval
        FOREIGN KEY (organization_id, approval_id, request_id, tool_definition_id, policy_version)
        REFERENCES approval_requests (
            organization_id, approval_id, request_id, tool_definition_id, policy_version
        )
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_tool_execution_request
        FOREIGN KEY (organization_id, request_id)
        REFERENCES support_requests (organization_id, request_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_tool_execution_policy
        FOREIGN KEY (organization_id, tool_definition_id, policy_version)
        REFERENCES organization_tool_policies (organization_id, tool_definition_id, policy_version)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_tool_execution_actor
        FOREIGN KEY (organization_id, executed_by_membership_id)
        REFERENCES organization_memberships (organization_id, membership_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT ck_tool_execution_status CHECK (
        BINARY status IN (BINARY 'PENDING', BINARY 'RUNNING', BINARY 'COMPLETED', BINARY 'FAILED')
    ),
    CONSTRAINT ck_tool_execution_result CHECK (
        (BINARY status = BINARY 'COMPLETED' AND result_metadata IS NOT NULL
            AND JSON_VALID(result_metadata) AND completed_at IS NOT NULL)
        OR (BINARY status IN (BINARY 'PENDING', BINARY 'RUNNING')
            AND result_metadata IS NULL AND completed_at IS NULL)
        OR (BINARY status = BINARY 'FAILED'
            AND result_metadata IS NULL AND completed_at IS NOT NULL)
    ),
    CONSTRAINT ck_tool_execution_times CHECK (
        (completed_at IS NULL OR completed_at >= started_at)
    ),
    CONSTRAINT ck_tool_execution_policy_version CHECK (policy_version > 0)
) ENGINE=InnoDB;

CREATE TABLE tool_execution_attempts (
    organization_id BINARY(16) NOT NULL,
    execution_id BINARY(16) NOT NULL,
    attempt_number INT NOT NULL,
    outcome VARCHAR(32) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    error_code VARCHAR(48) CHARACTER SET ascii COLLATE ascii_bin,
    result_metadata JSON,
    started_at DATETIME(6) NOT NULL,
    completed_at DATETIME(6),
    CONSTRAINT pk_tool_execution_attempts PRIMARY KEY (organization_id, execution_id, attempt_number),
    CONSTRAINT fk_tool_execution_attempt
        FOREIGN KEY (organization_id, execution_id)
        REFERENCES tool_executions (organization_id, execution_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT ck_tool_execution_attempt_number CHECK (attempt_number > 0),
    CONSTRAINT ck_tool_execution_attempt_times CHECK (
        completed_at IS NULL OR completed_at >= started_at
    ),
    CONSTRAINT ck_tool_execution_attempt_json CHECK (
        result_metadata IS NULL OR JSON_VALID(result_metadata)
    )
) ENGINE=InnoDB;

ALTER TABLE audit_events
    ADD COLUMN resource_identity_principal_id BINARY(16),
    ADD COLUMN membership_role_id BINARY(16),
    ADD COLUMN role_permission_id BINARY(16),
    ADD COLUMN document_id BINARY(16),
    ADD COLUMN chunk_id BINARY(16),
    ADD COLUMN document_role_grant_id BINARY(16),
    ADD COLUMN document_user_grant_id BINARY(16),
    ADD COLUMN tool_definition_id BINARY(16),
    ADD COLUMN policy_version INT,
    ADD COLUMN approval_id BINARY(16),
    ADD COLUMN execution_id BINARY(16),
    ADD COLUMN execution_attempt_number INT,
    ADD CONSTRAINT fk_audit_resource_identity
        FOREIGN KEY (resource_identity_principal_id)
        REFERENCES identity_principals (identity_principal_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    ADD CONSTRAINT fk_audit_membership_role
        FOREIGN KEY (organization_id, membership_role_id)
        REFERENCES membership_roles (organization_id, membership_role_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    ADD CONSTRAINT fk_audit_role_permission
        FOREIGN KEY (organization_id, role_permission_id)
        REFERENCES role_permissions (organization_id, role_permission_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    ADD CONSTRAINT fk_audit_document
        FOREIGN KEY (organization_id, document_id)
        REFERENCES knowledge_documents (organization_id, document_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    ADD CONSTRAINT fk_audit_chunk
        FOREIGN KEY (organization_id, chunk_id)
        REFERENCES knowledge_chunks (organization_id, chunk_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    ADD CONSTRAINT fk_audit_document_role_grant
        FOREIGN KEY (organization_id, document_role_grant_id)
        REFERENCES knowledge_document_role_grants (organization_id, document_role_grant_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    ADD CONSTRAINT fk_audit_document_user_grant
        FOREIGN KEY (organization_id, document_user_grant_id)
        REFERENCES knowledge_document_user_grants (organization_id, document_user_grant_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    ADD CONSTRAINT fk_audit_tool_definition
        FOREIGN KEY (tool_definition_id)
        REFERENCES tool_definitions (tool_definition_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    ADD CONSTRAINT fk_audit_tool_policy
        FOREIGN KEY (organization_id, tool_definition_id, policy_version)
        REFERENCES organization_tool_policies (organization_id, tool_definition_id, policy_version)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    ADD CONSTRAINT fk_audit_approval
        FOREIGN KEY (organization_id, approval_id)
        REFERENCES approval_requests (organization_id, approval_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    ADD CONSTRAINT fk_audit_execution
        FOREIGN KEY (organization_id, execution_id)
        REFERENCES tool_executions (organization_id, execution_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    ADD CONSTRAINT fk_audit_execution_attempt
        FOREIGN KEY (organization_id, execution_id, execution_attempt_number)
        REFERENCES tool_execution_attempts (organization_id, execution_id, attempt_number)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    ADD CONSTRAINT ck_audit_tool_policy_pair CHECK (
        (tool_definition_id IS NULL AND policy_version IS NULL)
        OR (tool_definition_id IS NOT NULL AND policy_version IS NOT NULL AND policy_version > 0)
    ),
    ADD CONSTRAINT ck_audit_execution_attempt_pair CHECK (
        (execution_id IS NULL AND execution_attempt_number IS NULL)
        OR (execution_id IS NOT NULL AND execution_attempt_number IS NOT NULL
            AND execution_attempt_number > 0)
    ),
    ADD CONSTRAINT ck_audit_platform_resource_scope CHECK (
        BINARY scope_kind <> BINARY 'PLATFORM'
        OR (
            request_id IS NULL
            AND agent_run_id IS NULL
            AND agent_definition_id IS NULL
            AND config_version IS NULL
            AND membership_role_id IS NULL
            AND role_permission_id IS NULL
            AND document_id IS NULL
            AND chunk_id IS NULL
            AND document_role_grant_id IS NULL
            AND document_user_grant_id IS NULL
            AND tool_definition_id IS NULL
            AND policy_version IS NULL
            AND approval_id IS NULL
            AND execution_id IS NULL
            AND execution_attempt_number IS NULL
        )
    );

INSERT INTO permission_catalog (permission_key, description, status)
VALUES
    ('approvals:create', 'Create request-bound simulated-tool approval proposals.', 'ACTIVE'),
    ('approvals:read', 'Read organization-authorized approval proposals and decisions.', 'ACTIVE'),
    ('approvals:review', 'Approve or reject an eligible organization-scoped proposal.', 'ACTIVE'),
    ('tools:configure', 'Create immutable organization-scoped simulated-tool policy revisions.', 'ACTIVE'),
    ('tools:execute', 'Execute an approved simulated tool under current policy.', 'ACTIVE'),
    ('audit:read', 'Read minimized audit events within the active organization.', 'ACTIVE');

INSERT INTO tool_definitions (
    tool_definition_id,
    tool_key,
    version,
    status,
    input_schema,
    simulated_only,
    created_at,
    updated_at
) VALUES (
    UNHEX('66666666666646668666666666666666'),
    'simulate.support-diagnostic',
    '1',
    'ACTIVE',
    '{"type":"object","required":["category","symptom"],"properties":{"category":{"type":"string","enum":["network","account","device","access"]},"symptom":{"type":"string","minLength":1,"maxLength":240}},"additionalProperties":false}',
    TRUE,
    UTC_TIMESTAMP(6),
    UTC_TIMESTAMP(6)
);
