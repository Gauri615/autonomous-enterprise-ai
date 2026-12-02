package com.autonomousenterprise.api.persistence.knowledge;

import com.autonomousenterprise.api.persistence.identity.AuditedUuidEntity;
import com.autonomousenterprise.api.persistence.identity.GrantStatus;
import com.autonomousenterprise.api.persistence.identity.Organization;
import com.autonomousenterprise.api.persistence.identity.OrganizationMembership;
import com.autonomousenterprise.api.persistence.identity.Role;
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
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(
		name = "knowledge_document_role_grants",
		uniqueConstraints = @UniqueConstraint(
				name = "uq_knowledge_document_role_grant_org_id",
				columnNames = { "organization_id", "document_role_grant_id" }))
public class KnowledgeDocumentRoleGrant extends AuditedUuidEntity {

	@Id
	@JdbcTypeCode(SqlTypes.BINARY)
	@Column(
			name = "document_role_grant_id",
			nullable = false,
			updatable = false,
			length = 16,
			columnDefinition = "BINARY(16)")
	private UUID documentRoleGrantId;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(
			name = "organization_id",
			nullable = false,
			updatable = false,
			columnDefinition = "BINARY(16)",
			foreignKey = @ForeignKey(name = "fk_knowledge_role_grant_organization"))
	private Organization organization;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumns(value = {
			@JoinColumn(
					name = "organization_id",
					referencedColumnName = "organization_id",
					insertable = false,
					updatable = false),
			@JoinColumn(
					name = "document_id",
					referencedColumnName = "document_id",
					nullable = false,
					updatable = false,
					columnDefinition = "BINARY(16)")
	}, foreignKey = @ForeignKey(name = "fk_knowledge_role_grant_document"))
	private KnowledgeDocument document;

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
	}, foreignKey = @ForeignKey(name = "fk_knowledge_role_grant_role"))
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
	}, foreignKey = @ForeignKey(name = "fk_knowledge_role_grant_grantor"))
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
	}, foreignKey = @ForeignKey(name = "fk_knowledge_role_grant_revoker"))
	private OrganizationMembership revokedBy;

	@Column(name = "revoked_at", columnDefinition = "DATETIME(6)")
	private Instant revokedAt;

	protected KnowledgeDocumentRoleGrant() {
	}

	public KnowledgeDocumentRoleGrant(
			Organization organization,
			KnowledgeDocument document,
			Role role,
			OrganizationMembership grantedBy,
			Instant grantedAt) {
		this.documentRoleGrantId = UUID.randomUUID();
		this.organization = Objects.requireNonNull(organization, "Organization is required.");
		this.document = requireSameOrganization(document, organization);
		this.role = requireSameOrganization(role, organization);
		this.grantedBy = requireSameOrganization(grantedBy, organization);
		this.grantedAt = Objects.requireNonNull(grantedAt, "Grant time is required.");
		this.status = GrantStatus.ACTIVE;
	}

	public UUID getDocumentRoleGrantId() {
		return documentRoleGrantId;
	}

	public Organization getOrganization() {
		return organization;
	}

	public KnowledgeDocument getDocument() {
		return document;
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
			throw new IllegalStateException("Only an active document role grant can be revoked.");
		}
		revokedBy = requireSameOrganization(actor, organization);
		revokedAt = Objects.requireNonNull(at, "Revocation time is required.");
		if (revokedAt.isBefore(grantedAt)) {
			throw new IllegalArgumentException("Revocation time cannot precede grant time.");
		}
		status = GrantStatus.REVOKED;
	}

	private static KnowledgeDocument requireSameOrganization(
			KnowledgeDocument document, Organization organization) {
		Objects.requireNonNull(document, "Document is required.");
		if (!organization.getOrganizationId().equals(document.getOrganization().getOrganizationId())) {
			throw new IllegalArgumentException("Document must belong to the same organization.");
		}
		return document;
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
		Objects.requireNonNull(membership, "Membership is required.");
		if (!organization.getOrganizationId().equals(membership.getOrganization().getOrganizationId())) {
			throw new IllegalArgumentException("Membership must belong to the same organization.");
		}
		return membership;
	}
}
