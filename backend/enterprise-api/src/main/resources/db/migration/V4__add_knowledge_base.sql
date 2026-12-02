CREATE TABLE knowledge_documents (
    document_id BINARY(16) NOT NULL,
    organization_id BINARY(16) NOT NULL,
    curated_by_membership_id BINARY(16),
    document_key VARCHAR(100) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    revision INT NOT NULL,
    title VARCHAR(255) CHARACTER SET utf8mb4 NOT NULL,
    source_reference VARCHAR(1000) CHARACTER SET utf8mb4,
    access_mode VARCHAR(32) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    status VARCHAR(16) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    content_hash BINARY(32),
    row_version BIGINT NOT NULL DEFAULT 0,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    CONSTRAINT pk_knowledge_documents PRIMARY KEY (document_id),
    CONSTRAINT uq_knowledge_document_org_id UNIQUE (organization_id, document_id),
    CONSTRAINT uq_knowledge_document_key_revision
        UNIQUE (organization_id, document_key, revision),
    KEY ix_knowledge_document_listing (organization_id, status, created_at, document_id),
    CONSTRAINT fk_knowledge_document_organization
        FOREIGN KEY (organization_id)
        REFERENCES organizations (organization_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_knowledge_document_curator
        FOREIGN KEY (organization_id, curated_by_membership_id)
        REFERENCES organization_memberships (organization_id, membership_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT ck_knowledge_document_revision CHECK (revision > 0),
    CONSTRAINT ck_knowledge_document_key_length CHECK (
        OCTET_LENGTH(document_key) BETWEEN 1 AND 100
    ),
    CONSTRAINT ck_knowledge_document_access_mode CHECK (
        BINARY access_mode IN (BINARY 'ORGANIZATION_WIDE', BINARY 'RESTRICTED')
    ),
    CONSTRAINT ck_knowledge_document_status CHECK (
        BINARY status IN (BINARY 'DRAFT', BINARY 'ACTIVE', BINARY 'ARCHIVED')
    ),
    CONSTRAINT ck_knowledge_document_content_hash CHECK (
        (BINARY status = BINARY 'DRAFT' AND content_hash IS NULL)
        OR (BINARY status IN (BINARY 'ACTIVE', BINARY 'ARCHIVED') AND content_hash IS NOT NULL)
    ),
    CONSTRAINT ck_knowledge_document_title_length CHECK (
        OCTET_LENGTH(title) BETWEEN 1 AND 1020
    ),
    CONSTRAINT ck_knowledge_document_source_reference_length CHECK (
        source_reference IS NULL OR OCTET_LENGTH(source_reference) BETWEEN 1 AND 4000
    )
) ENGINE=InnoDB;

CREATE TABLE knowledge_chunks (
    chunk_id BINARY(16) NOT NULL,
    organization_id BINARY(16) NOT NULL,
    document_id BINARY(16) NOT NULL,
    chunk_number INT NOT NULL,
    content TEXT CHARACTER SET utf8mb4 NOT NULL,
    content_hash BINARY(32) NOT NULL,
    created_at DATETIME(6) NOT NULL,
    CONSTRAINT pk_knowledge_chunks PRIMARY KEY (chunk_id),
    CONSTRAINT uq_knowledge_chunk_org_id UNIQUE (organization_id, chunk_id),
    CONSTRAINT uq_knowledge_chunk_document_number
        UNIQUE (organization_id, document_id, chunk_number),
    KEY ix_knowledge_chunk_document_order (organization_id, document_id, chunk_number),
    CONSTRAINT fk_knowledge_chunk_organization
        FOREIGN KEY (organization_id)
        REFERENCES organizations (organization_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_knowledge_chunk_document
        FOREIGN KEY (organization_id, document_id)
        REFERENCES knowledge_documents (organization_id, document_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT ck_knowledge_chunk_number CHECK (chunk_number > 0),
    CONSTRAINT ck_knowledge_chunk_content_length CHECK (
        OCTET_LENGTH(content) BETWEEN 1 AND 8000
    )
) ENGINE=InnoDB;

CREATE TABLE knowledge_document_role_grants (
    document_role_grant_id BINARY(16) NOT NULL,
    organization_id BINARY(16) NOT NULL,
    document_id BINARY(16) NOT NULL,
    role_id BINARY(16) NOT NULL,
    status VARCHAR(16) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    granted_by_membership_id BINARY(16) NOT NULL,
    granted_at DATETIME(6) NOT NULL,
    revoked_by_membership_id BINARY(16),
    revoked_at DATETIME(6),
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    CONSTRAINT pk_knowledge_document_role_grants PRIMARY KEY (document_role_grant_id),
    CONSTRAINT uq_knowledge_document_role_grant_org_id
        UNIQUE (organization_id, document_role_grant_id),
    KEY ix_knowledge_role_grant_effective
        (organization_id, document_id, role_id, status),
    KEY ix_knowledge_role_grant_grantor (organization_id, granted_by_membership_id),
    KEY ix_knowledge_role_grant_revoker (organization_id, revoked_by_membership_id),
    CONSTRAINT fk_knowledge_role_grant_organization
        FOREIGN KEY (organization_id)
        REFERENCES organizations (organization_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_knowledge_role_grant_document
        FOREIGN KEY (organization_id, document_id)
        REFERENCES knowledge_documents (organization_id, document_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_knowledge_role_grant_role
        FOREIGN KEY (organization_id, role_id)
        REFERENCES roles (organization_id, role_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_knowledge_role_grant_grantor
        FOREIGN KEY (organization_id, granted_by_membership_id)
        REFERENCES organization_memberships (organization_id, membership_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_knowledge_role_grant_revoker
        FOREIGN KEY (organization_id, revoked_by_membership_id)
        REFERENCES organization_memberships (organization_id, membership_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT ck_knowledge_role_grant_status CHECK (
        BINARY status IN (BINARY 'ACTIVE', BINARY 'REVOKED')
    ),
    CONSTRAINT ck_knowledge_role_grant_revoked_at CHECK (
        (BINARY status = BINARY 'ACTIVE' AND revoked_by_membership_id IS NULL AND revoked_at IS NULL)
        OR (BINARY status = BINARY 'REVOKED'
            AND revoked_by_membership_id IS NOT NULL
            AND revoked_at IS NOT NULL
            AND revoked_at >= granted_at)
    )
) ENGINE=InnoDB;

CREATE TABLE knowledge_document_user_grants (
    document_user_grant_id BINARY(16) NOT NULL,
    organization_id BINARY(16) NOT NULL,
    document_id BINARY(16) NOT NULL,
    membership_id BINARY(16) NOT NULL,
    status VARCHAR(16) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    granted_by_membership_id BINARY(16) NOT NULL,
    granted_at DATETIME(6) NOT NULL,
    revoked_by_membership_id BINARY(16),
    revoked_at DATETIME(6),
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    CONSTRAINT pk_knowledge_document_user_grants PRIMARY KEY (document_user_grant_id),
    CONSTRAINT uq_knowledge_document_user_grant_org_id
        UNIQUE (organization_id, document_user_grant_id),
    KEY ix_knowledge_user_grant_effective
        (organization_id, document_id, membership_id, status),
    KEY ix_knowledge_user_grant_grantor (organization_id, granted_by_membership_id),
    KEY ix_knowledge_user_grant_revoker (organization_id, revoked_by_membership_id),
    CONSTRAINT fk_knowledge_user_grant_organization
        FOREIGN KEY (organization_id)
        REFERENCES organizations (organization_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_knowledge_user_grant_document
        FOREIGN KEY (organization_id, document_id)
        REFERENCES knowledge_documents (organization_id, document_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_knowledge_user_grant_membership
        FOREIGN KEY (organization_id, membership_id)
        REFERENCES organization_memberships (organization_id, membership_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_knowledge_user_grant_grantor
        FOREIGN KEY (organization_id, granted_by_membership_id)
        REFERENCES organization_memberships (organization_id, membership_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_knowledge_user_grant_revoker
        FOREIGN KEY (organization_id, revoked_by_membership_id)
        REFERENCES organization_memberships (organization_id, membership_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT ck_knowledge_user_grant_status CHECK (
        BINARY status IN (BINARY 'ACTIVE', BINARY 'REVOKED')
    ),
    CONSTRAINT ck_knowledge_user_grant_revoked_at CHECK (
        (BINARY status = BINARY 'ACTIVE' AND revoked_by_membership_id IS NULL AND revoked_at IS NULL)
        OR (BINARY status = BINARY 'REVOKED'
            AND revoked_by_membership_id IS NOT NULL
            AND revoked_at IS NOT NULL
            AND revoked_at >= granted_at)
    )
) ENGINE=InnoDB;

CREATE TABLE message_sources (
    organization_id BINARY(16) NOT NULL,
    message_id BINARY(16) NOT NULL,
    chunk_id BINARY(16) NOT NULL,
    source_rank INT NOT NULL,
    created_at DATETIME(6) NOT NULL,
    CONSTRAINT pk_message_sources PRIMARY KEY (organization_id, message_id, chunk_id),
    CONSTRAINT uq_message_source_rank UNIQUE (organization_id, message_id, source_rank),
    KEY ix_message_source_chunk (organization_id, chunk_id),
    CONSTRAINT fk_message_source_message
        FOREIGN KEY (organization_id, message_id)
        REFERENCES request_messages (organization_id, message_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_message_source_chunk
        FOREIGN KEY (organization_id, chunk_id)
        REFERENCES knowledge_chunks (organization_id, chunk_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT ck_message_source_rank CHECK (source_rank > 0)
) ENGINE=InnoDB;
