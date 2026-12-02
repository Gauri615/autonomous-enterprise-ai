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
		name = "membership_roles",
		uniqueConstraints = @UniqueConstraint(
				name = "uq_membership_role_org_id",
				columnNames = { "organization_id", "membership_role_id" }))
public class MembershipRole extends AuditedUuidEntity {

	@Id
	@JdbcTypeCode(SqlTypes.BINARY)
	@Column(
			name = "membership_role_id",
			nullable = false,
			updatable = false,
			length = 16,
			columnDefinition = "BINARY(16)")
	private UUID membershipRoleId;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(
			name = "organization_id",
			nullable = false,
			updatable = false,
			columnDefinition = "BINARY(16)",
			foreignKey = @ForeignKey(name = "fk_membership_role_organization"))
	private Organization organization;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumns(value = {
			@JoinColumn(
					name = "organization_id",
					referencedColumnName = "organization_id",
					insertable = false,
					updatable = false),
			@JoinColumn(
					name = "membership_id",
					referencedColumnName = "membership_id",
					nullable = false,
					updatable = false,
					columnDefinition = "BINARY(16)")
	}, foreignKey = @ForeignKey(name = "fk_membership_role_membership"))
	private OrganizationMembership membership;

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
	}, foreignKey = @ForeignKey(name = "fk_membership_role_role"))
	private Role role;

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
	}, foreignKey = @ForeignKey(name = "fk_membership_role_grantor"))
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
	}, foreignKey = @ForeignKey(name = "fk_membership_role_revoker"))
	private OrganizationMembership revokedBy;

	@Column(name = "revoked_at", columnDefinition = "DATETIME(6)")
	private Instant revokedAt;

	protected MembershipRole() {
	}

	public MembershipRole(
			Organization organization,
			OrganizationMembership membership,
			Role role,
			OrganizationMembership grantedBy,
			Instant grantedAt) {
		this(UUID.randomUUID(), organization, membership, role, grantedBy, grantedAt);
	}

	public MembershipRole(
			UUID membershipRoleId,
			Organization organization,
			OrganizationMembership membership,
			Role role,
			OrganizationMembership grantedBy,
			Instant grantedAt) {
		this.membershipRoleId = Objects.requireNonNull(membershipRoleId, "Membership role ID is required.");
		this.organization = Objects.requireNonNull(organization, "Organization is required.");
		this.membership = requireSameOrganization(membership, organization, "Membership");
		this.role = requireSameOrganization(role, organization, "Role");
		this.grantedBy = requireSameOrganization(grantedBy, organization, "Grantor membership");
		this.grantedAt = Objects.requireNonNull(grantedAt, "Grant time is required.");
		this.status = GrantStatus.ACTIVE;
	}

	public UUID getMembershipRoleId() {
		return membershipRoleId;
	}

	public Organization getOrganization() {
		return organization;
	}

	public OrganizationMembership getMembership() {
		return membership;
	}

	public Role getRole() {
		return role;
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
			throw new IllegalStateException("Only an active membership role can be revoked.");
		}
		OrganizationMembership revoker = requireSameOrganization(actor, organization, "Revoker membership");
		Instant revocationTime = Objects.requireNonNull(at, "Revocation time is required.");
		if (revocationTime.isBefore(grantedAt)) {
			throw new IllegalArgumentException("Revocation time cannot precede grant time.");
		}
		revokedBy = revoker;
		revokedAt = revocationTime;
		status = GrantStatus.REVOKED;
	}

	@PrePersist
	private void ensureMembershipRoleId() {
		if (membershipRoleId == null) {
			membershipRoleId = UUID.randomUUID();
		}
	}

	private static OrganizationMembership requireSameOrganization(
			OrganizationMembership membership, Organization organization, String label) {
		Objects.requireNonNull(membership, label + " is required.");
		if (!organization.getOrganizationId().equals(membership.getOrganization().getOrganizationId())) {
			throw new IllegalArgumentException(label + " must belong to the same organization.");
		}
		return membership;
	}

	private static Role requireSameOrganization(Role role, Organization organization, String label) {
		Objects.requireNonNull(role, label + " is required.");
		if (!organization.getOrganizationId().equals(role.getOrganization().getOrganizationId())) {
			throw new IllegalArgumentException(label + " must belong to the same organization.");
		}
		return role;
	}
}
