package com.autonomousenterprise.api.persistence.knowledge;

import com.autonomousenterprise.api.persistence.identity.AuditedUuidEntity;
import com.autonomousenterprise.api.persistence.identity.GrantStatus;
import com.autonomousenterprise.api.persistence.identity.Organization;
import com.autonomousenterprise.api.persistence.identity.OrganizationMembership;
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
		name = "knowledge_document_user_grants",
		uniqueConstraints = @UniqueConstraint(
				name = "uq_knowledge_document_user_grant_org_id",
				columnNames = { "organization_id", "document_user_grant_id" }))
public class KnowledgeDocumentUserGrant extends AuditedUuidEntity {

	@Id
	@JdbcTypeCode(SqlTypes.BINARY)
	@Column(
			name = "document_user_grant_id",
			nullable = false,
			updatable = false,
			length = 16,
			columnDefinition = "BINARY(16)")
	private UUID documentUserGrantId;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(
			name = "organization_id",
			nullable = false,
			updatable = false,
			columnDefinition = "BINARY(16)",
			foreignKey = @ForeignKey(name = "fk_knowledge_user_grant_organization"))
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
	}, foreignKey = @ForeignKey(name = "fk_knowledge_user_grant_document"))
	private KnowledgeDocument document;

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
	}, foreignKey = @ForeignKey(name = "fk_knowledge_user_grant_membership"))
	private OrganizationMembership membership;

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
	}, foreignKey = @ForeignKey(name = "fk_knowledge_user_grant_grantor"))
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
	}, foreignKey = @ForeignKey(name = "fk_knowledge_user_grant_revoker"))
	private OrganizationMembership revokedBy;

	@Column(name = "revoked_at", columnDefinition = "DATETIME(6)")
	private Instant revokedAt;

	protected KnowledgeDocumentUserGrant() {
	}

	public KnowledgeDocumentUserGrant(
			Organization organization,
			KnowledgeDocument document,
			OrganizationMembership membership,
			OrganizationMembership grantedBy,
			Instant grantedAt) {
		this.documentUserGrantId = UUID.randomUUID();
		this.organization = Objects.requireNonNull(organization, "Organization is required.");
		this.document = requireSameOrganization(document, organization);
		this.membership = requireSameOrganization(membership, organization);
		this.grantedBy = requireSameOrganization(grantedBy, organization);
		this.grantedAt = Objects.requireNonNull(grantedAt, "Grant time is required.");
		this.status = GrantStatus.ACTIVE;
	}

	public UUID getDocumentUserGrantId() {
		return documentUserGrantId;
	}

	public Organization getOrganization() {
		return organization;
	}

	public KnowledgeDocument getDocument() {
		return document;
	}

	public OrganizationMembership getMembership() {
		return membership;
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
			throw new IllegalStateException("Only an active document membership grant can be revoked.");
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

	private static OrganizationMembership requireSameOrganization(
			OrganizationMembership membership, Organization organization) {
		Objects.requireNonNull(membership, "Membership is required.");
		if (!organization.getOrganizationId().equals(membership.getOrganization().getOrganizationId())) {
			throw new IllegalArgumentException("Membership must belong to the same organization.");
		}
		return membership;
	}
}
