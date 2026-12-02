package com.autonomousenterprise.api.persistence.identity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinColumns;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(
		name = "role_permissions",
		uniqueConstraints = @UniqueConstraint(
				name = "uq_role_permission_org_id",
				columnNames = { "organization_id", "role_permission_id" }))
public class RolePermission extends AuditedUuidEntity {

	@Id
	@JdbcTypeCode(SqlTypes.BINARY)
	@Column(
			name = "role_permission_id",
			nullable = false,
			updatable = false,
			length = 16,
			columnDefinition = "BINARY(16)")
	private UUID rolePermissionId;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(
			name = "organization_id",
			nullable = false,
			updatable = false,
			columnDefinition = "BINARY(16)",
			foreignKey = @ForeignKey(name = "fk_role_permission_organization"))
	private Organization organization;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumns(value = {
			@JoinColumn(
					name = "organization_id",
					referencedColumnName = "organization_id",
					insertable = false,
					updatable = false),
			@JoinColumn(
					name = "role_id",
					referencedColumnName = "role_id",
					nullable = false,
					updatable = false,
					columnDefinition = "BINARY(16)")
	}, foreignKey = @ForeignKey(name = "fk_role_permission_role"))
	private Role role;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(
			name = "permission_key",
			referencedColumnName = "permission_key",
			nullable = false,
			updatable = false,
			foreignKey = @ForeignKey(name = "fk_role_permission_catalog"))
	private PermissionCatalog permission;

	@Enumerated(EnumType.STRING)
	@Column(name = "status", nullable = false, length = 16, columnDefinition = "VARCHAR(16)")
	private GrantStatus status;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumns(value = {
			@JoinColumn(
					name = "organization_id",
					referencedColumnName = "organization_id",
					insertable = false,
					updatable = false),
			@JoinColumn(
					name = "granted_by_membership_id",
					referencedColumnName = "membership_id",
					nullable = false,
					updatable = false,
					columnDefinition = "BINARY(16)")
	}, foreignKey = @ForeignKey(name = "fk_role_permission_grantor"))
	private OrganizationMembership grantedBy;

	@Column(name = "granted_at", nullable = false, updatable = false, columnDefinition = "DATETIME(6)")
	private Instant grantedAt;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumns(value = {
			@JoinColumn(
					name = "organization_id",
					referencedColumnName = "organization_id",
					insertable = false,
					updatable = false),
			@JoinColumn(
					name = "revoked_by_membership_id",
					referencedColumnName = "membership_id",
					columnDefinition = "BINARY(16)")
	}, foreignKey = @ForeignKey(name = "fk_role_permission_revoker"))
	private OrganizationMembership revokedBy;

	@Column(name = "revoked_at", columnDefinition = "DATETIME(6)")
	private Instant revokedAt;

	protected RolePermission() {
	}

	public RolePermission(
			Organization organization,
			Role role,
			PermissionCatalog permission,
			OrganizationMembership grantedBy,
			Instant grantedAt) {
		this(UUID.randomUUID(), organization, role, permission, grantedBy, grantedAt);
	}

	public RolePermission(
			UUID rolePermissionId,
			Organization organization,
			Role role,
			PermissionCatalog permission,
			OrganizationMembership grantedBy,
			Instant grantedAt) {
		this.rolePermissionId = Objects.requireNonNull(rolePermissionId, "Role permission ID is required.");
		this.organization = Objects.requireNonNull(organization, "Organization is required.");
		this.role = requireSameOrganization(role, organization);
		this.permission = Objects.requireNonNull(permission, "Permission is required.");
		this.grantedBy = requireSameOrganization(grantedBy, organization);
		this.grantedAt = Objects.requireNonNull(grantedAt, "Grant time is required.");
		this.status = GrantStatus.ACTIVE;
	}

	public UUID getRolePermissionId() {
		return rolePermissionId;
	}

	public Organization getOrganization() {
		return organization;
	}

	public Role getRole() {
		return role;
	}

	public PermissionCatalog getPermission() {
		return permission;
	}

	public GrantStatus getStatus() {
		return status;
	}

	public OrganizationMembership getGrantedBy() {
		return grantedBy;
	}

	public Instant getGrantedAt() {
		return grantedAt;
	}

	public OrganizationMembership getRevokedBy() {
		return revokedBy;
	}

	public Instant getRevokedAt() {
		return revokedAt;
	}

	public void revoke(OrganizationMembership actor, Instant at) {
		if (status != GrantStatus.ACTIVE) {
			throw new IllegalStateException("Only an active role permission can be revoked.");
		}
		OrganizationMembership revoker = requireSameOrganization(actor, organization);
		Instant revocationTime = Objects.requireNonNull(at, "Revocation time is required.");
		if (revocationTime.isBefore(grantedAt)) {
			throw new IllegalArgumentException("Revocation time cannot precede grant time.");
		}
		revokedBy = revoker;
		revokedAt = revocationTime;
		status = GrantStatus.REVOKED;
	}

	@PrePersist
	private void ensureRolePermissionId() {
		if (rolePermissionId == null) {
			rolePermissionId = UUID.randomUUID();
		}
	}

	private static Role requireSameOrganization(Role role, Organization organization) {
		Objects.requireNonNull(role, "Role is required.");
		if (!organization.getOrganizationId().equals(role.getOrganization().getOrganizationId())) {
			throw new IllegalArgumentException("Role must belong to the same organization.");
		}
		return role;
	}

	private static OrganizationMembership requireSameOrganization(
			OrganizationMembership membership, Organization organization) {
		Objects.requireNonNull(membership, "Granting membership is required.");
		if (!organization.getOrganizationId().equals(membership.getOrganization().getOrganizationId())) {
			throw new IllegalArgumentException("Granting membership must belong to the same organization.");
		}
		return membership;
	}
}
