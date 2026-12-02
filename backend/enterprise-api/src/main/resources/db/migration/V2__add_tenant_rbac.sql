CREATE TABLE roles (
    role_id BINARY(16) NOT NULL,
    organization_id BINARY(16) NOT NULL,
    role_key VARCHAR(100) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    display_name VARCHAR(255) CHARACTER SET utf8mb4 NOT NULL,
    description VARCHAR(1000) CHARACTER SET utf8mb4,
    status VARCHAR(16) CHARACTER SET ascii COLLATE ascii_bin NOT NULL DEFAULT 'ACTIVE',
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    CONSTRAINT pk_roles PRIMARY KEY (role_id),
    CONSTRAINT uq_role_org_role_key UNIQUE (organization_id, role_key),
    CONSTRAINT uq_role_org_role_id UNIQUE (organization_id, role_id),
    CONSTRAINT fk_role_organization
        FOREIGN KEY (organization_id)
        REFERENCES organizations (organization_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT ck_role_status CHECK (
        BINARY status IN (BINARY 'ACTIVE', BINARY 'INACTIVE')
    ),
    CONSTRAINT ck_role_key_length CHECK (
        OCTET_LENGTH(role_key) BETWEEN 1 AND 100
    )
) ENGINE=InnoDB;

CREATE TABLE permission_catalog (
    permission_key VARCHAR(100) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    description VARCHAR(1000) CHARACTER SET utf8mb4 NOT NULL,
    status VARCHAR(16) CHARACTER SET ascii COLLATE ascii_bin NOT NULL DEFAULT 'ACTIVE',
    CONSTRAINT pk_permission_catalog PRIMARY KEY (permission_key),
    CONSTRAINT ck_permission_catalog_status CHECK (
        BINARY status IN (BINARY 'ACTIVE', BINARY 'INACTIVE')
    ),
    CONSTRAINT ck_permission_catalog_key_length CHECK (
        OCTET_LENGTH(permission_key) BETWEEN 1 AND 100
    )
) ENGINE=InnoDB;

CREATE TABLE membership_roles (
    membership_role_id BINARY(16) NOT NULL,
    organization_id BINARY(16) NOT NULL,
    membership_id BINARY(16) NOT NULL,
    role_id BINARY(16) NOT NULL,
    status VARCHAR(16) CHARACTER SET ascii COLLATE ascii_bin NOT NULL DEFAULT 'ACTIVE',
    granted_by_membership_id BINARY(16) NOT NULL,
    granted_at DATETIME(6) NOT NULL,
    revoked_by_membership_id BINARY(16),
    revoked_at DATETIME(6),
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    CONSTRAINT pk_membership_roles PRIMARY KEY (membership_role_id),
    CONSTRAINT uq_membership_role_org_id UNIQUE (organization_id, membership_role_id),
    KEY ix_membership_role_effective (organization_id, membership_id, status, role_id),
    KEY ix_membership_role_grantor (organization_id, granted_by_membership_id),
    KEY ix_membership_role_revoker (organization_id, revoked_by_membership_id),
    CONSTRAINT fk_membership_role_organization
        FOREIGN KEY (organization_id)
        REFERENCES organizations (organization_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_membership_role_membership
        FOREIGN KEY (organization_id, membership_id)
        REFERENCES organization_memberships (organization_id, membership_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_membership_role_role
        FOREIGN KEY (organization_id, role_id)
        REFERENCES roles (organization_id, role_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_membership_role_grantor
        FOREIGN KEY (organization_id, granted_by_membership_id)
        REFERENCES organization_memberships (organization_id, membership_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_membership_role_revoker
        FOREIGN KEY (organization_id, revoked_by_membership_id)
        REFERENCES organization_memberships (organization_id, membership_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT ck_membership_role_status CHECK (
        BINARY status IN (BINARY 'ACTIVE', BINARY 'REVOKED')
    ),
    CONSTRAINT ck_membership_role_revoked_at CHECK (
        (BINARY status = BINARY 'REVOKED'
            AND revoked_at IS NOT NULL
            AND revoked_by_membership_id IS NOT NULL
            AND revoked_at >= granted_at)
        OR (BINARY status = BINARY 'ACTIVE'
            AND revoked_at IS NULL
            AND revoked_by_membership_id IS NULL)
    )
) ENGINE=InnoDB;

CREATE TABLE role_permissions (
    role_permission_id BINARY(16) NOT NULL,
    organization_id BINARY(16) NOT NULL,
    role_id BINARY(16) NOT NULL,
    permission_key VARCHAR(100) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    status VARCHAR(16) CHARACTER SET ascii COLLATE ascii_bin NOT NULL DEFAULT 'ACTIVE',
    granted_by_membership_id BINARY(16) NOT NULL,
    granted_at DATETIME(6) NOT NULL,
    revoked_by_membership_id BINARY(16),
    revoked_at DATETIME(6),
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    CONSTRAINT pk_role_permissions PRIMARY KEY (role_permission_id),
    CONSTRAINT uq_role_permission_org_id UNIQUE (organization_id, role_permission_id),
    KEY ix_role_permission_effective (organization_id, role_id, status, permission_key),
    KEY ix_role_permission_grantor (organization_id, granted_by_membership_id),
    KEY ix_role_permission_revoker (organization_id, revoked_by_membership_id),
    CONSTRAINT fk_role_permission_organization
        FOREIGN KEY (organization_id)
        REFERENCES organizations (organization_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_role_permission_role
        FOREIGN KEY (organization_id, role_id)
        REFERENCES roles (organization_id, role_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_role_permission_catalog
        FOREIGN KEY (permission_key)
        REFERENCES permission_catalog (permission_key)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_role_permission_grantor
        FOREIGN KEY (organization_id, granted_by_membership_id)
        REFERENCES organization_memberships (organization_id, membership_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_role_permission_revoker
        FOREIGN KEY (organization_id, revoked_by_membership_id)
        REFERENCES organization_memberships (organization_id, membership_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT ck_role_permission_status CHECK (
        BINARY status IN (BINARY 'ACTIVE', BINARY 'REVOKED')
    ),
    CONSTRAINT ck_role_permission_revoked_at CHECK (
        (BINARY status = BINARY 'REVOKED'
            AND revoked_at IS NOT NULL
            AND revoked_by_membership_id IS NOT NULL
            AND revoked_at >= granted_at)
        OR (BINARY status = BINARY 'ACTIVE'
            AND revoked_at IS NULL
            AND revoked_by_membership_id IS NULL)
    )
) ENGINE=InnoDB;
