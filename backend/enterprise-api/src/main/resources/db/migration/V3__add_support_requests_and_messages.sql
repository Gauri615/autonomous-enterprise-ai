CREATE TABLE support_requests (
    request_id BINARY(16) NOT NULL,
    organization_id BINARY(16) NOT NULL,
    requester_membership_id BINARY(16) NOT NULL,
    assigned_to_membership_id BINARY(16),
    title VARCHAR(255) CHARACTER SET utf8mb4 NOT NULL,
    description TEXT CHARACTER SET utf8mb4 NOT NULL,
    status VARCHAR(32) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    resolved_at DATETIME(6),
    idempotency_key_hash BINARY(32) NOT NULL,
    request_fingerprint BINARY(32) NOT NULL,
    row_version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT pk_support_requests PRIMARY KEY (request_id),
    CONSTRAINT uq_support_request_org_id UNIQUE (organization_id, request_id),
    CONSTRAINT uq_support_request_idempotency
        UNIQUE (organization_id, requester_membership_id, idempotency_key_hash),
    KEY ix_support_request_requester (organization_id, requester_membership_id, created_at, request_id),
    KEY ix_support_request_assignee (organization_id, assigned_to_membership_id, status, created_at, request_id),
    KEY ix_support_request_status (organization_id, status, created_at, request_id),
    CONSTRAINT fk_support_request_organization
        FOREIGN KEY (organization_id)
        REFERENCES organizations (organization_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_support_request_requester
        FOREIGN KEY (organization_id, requester_membership_id)
        REFERENCES organization_memberships (organization_id, membership_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_support_request_assignee
        FOREIGN KEY (organization_id, assigned_to_membership_id)
        REFERENCES organization_memberships (organization_id, membership_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT ck_support_request_status CHECK (
        BINARY status IN (
            BINARY 'OPEN',
            BINARY 'IN_PROGRESS',
            BINARY 'ANSWERED',
            BINARY 'ESCALATED',
            BINARY 'AWAITING_APPROVAL',
            BINARY 'REJECTED',
            BINARY 'FAILED',
            BINARY 'CLOSED'
        )
    ),
    CONSTRAINT ck_support_request_resolved_at CHECK (
        (BINARY status IN (BINARY 'ANSWERED', BINARY 'REJECTED', BINARY 'FAILED', BINARY 'CLOSED')
            AND resolved_at IS NOT NULL)
        OR (BINARY status NOT IN (BINARY 'ANSWERED', BINARY 'REJECTED', BINARY 'FAILED', BINARY 'CLOSED')
            AND resolved_at IS NULL)
    ),
    CONSTRAINT ck_support_request_title_length CHECK (
        OCTET_LENGTH(title) BETWEEN 1 AND 1020
    ),
    CONSTRAINT ck_support_request_description_length CHECK (
        OCTET_LENGTH(description) BETWEEN 1 AND 48000
    )
) ENGINE=InnoDB;

CREATE TABLE request_messages (
    message_id BINARY(16) NOT NULL,
    organization_id BINARY(16) NOT NULL,
    request_id BINARY(16) NOT NULL,
    author_membership_id BINARY(16),
    author_kind VARCHAR(16) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    message_kind VARCHAR(32) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    body TEXT CHARACTER SET utf8mb4 NOT NULL,
    created_at DATETIME(6) NOT NULL,
    idempotency_key_hash BINARY(32),
    request_fingerprint BINARY(32),
    CONSTRAINT pk_request_messages PRIMARY KEY (message_id),
    CONSTRAINT uq_request_message_org_id UNIQUE (organization_id, message_id),
    CONSTRAINT uq_request_message_idempotency
        UNIQUE (organization_id, author_membership_id, idempotency_key_hash),
    KEY ix_request_message_request_order (organization_id, request_id, created_at, message_id),
    KEY ix_request_message_author (organization_id, author_membership_id, created_at),
    CONSTRAINT fk_request_message_organization
        FOREIGN KEY (organization_id)
        REFERENCES organizations (organization_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_request_message_request
        FOREIGN KEY (organization_id, request_id)
        REFERENCES support_requests (organization_id, request_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_request_message_author
        FOREIGN KEY (organization_id, author_membership_id)
        REFERENCES organization_memberships (organization_id, membership_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT ck_request_message_author CHECK (
        (BINARY author_kind = BINARY 'MEMBERSHIP' AND author_membership_id IS NOT NULL)
        OR (BINARY author_kind IN (BINARY 'SYSTEM', BINARY 'AI') AND author_membership_id IS NULL)
    ),
    CONSTRAINT ck_request_message_kind CHECK (
        BINARY message_kind IN (
            BINARY 'CLARIFICATION',
            BINARY 'RESPONSE',
            BINARY 'INTERNAL_NOTE'
        )
    ),
    CONSTRAINT ck_request_message_idempotency CHECK (
        (idempotency_key_hash IS NULL AND request_fingerprint IS NULL)
        OR (idempotency_key_hash IS NOT NULL AND request_fingerprint IS NOT NULL)
    ),
    CONSTRAINT ck_request_message_body_length CHECK (
        OCTET_LENGTH(body) BETWEEN 1 AND 48000
    )
) ENGINE=InnoDB;
