package com.autonomousenterprise.api.persistence.knowledge;

import com.autonomousenterprise.api.persistence.identity.AuditedUuidEntity;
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
import jakarta.persistence.Version;
import java.util.Objects;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(
		name = "knowledge_documents",
		uniqueConstraints = {
				@UniqueConstraint(
						name = "uq_knowledge_document_org_id",
						columnNames = { "organization_id", "document_id" }),
				@UniqueConstraint(
						name = "uq_knowledge_document_key_revision",
						columnNames = { "organization_id", "document_key", "revision" })
		})
public class KnowledgeDocument extends AuditedUuidEntity {

	@Id
	@JdbcTypeCode(SqlTypes.BINARY)
	@Column(name = "document_id", nullable = false, updatable = false, length = 16, columnDefinition = "BINARY(16)")
	private UUID documentId;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(
			name = "organization_id",
			nullable = false,
			updatable = false,
			columnDefinition = "BINARY(16)",
			foreignKey = @ForeignKey(name = "fk_knowledge_document_organization"))
	private Organization organization;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumns(value = {
			@JoinColumn(
					name = "organization_id",
					referencedColumnName = "organization_id",
					insertable = false,
					updatable = false),
			@JoinColumn(
					name = "curated_by_membership_id",
					referencedColumnName = "membership_id",
					columnDefinition = "BINARY(16)")
	}, foreignKey = @ForeignKey(name = "fk_knowledge_document_curator"))
	private OrganizationMembership curatedByMembership;

	@Column(name = "document_key", nullable = false, length = 100, columnDefinition = "VARCHAR(100)")
	private String documentKey;

	@Column(name = "revision", nullable = false)
	private int revision;

	@Column(name = "title", nullable = false, length = 255)
	private String title;

	@Column(name = "source_reference", length = 1000)
	private String sourceReference;

	@Enumerated(EnumType.STRING)
	@Column(name = "access_mode", nullable = false, length = 32, columnDefinition = "VARCHAR(32)")
	private KnowledgeAccessMode accessMode;

	@Enumerated(EnumType.STRING)
	@Column(name = "status", nullable = false, length = 16, columnDefinition = "VARCHAR(16)")
	private KnowledgeDocumentStatus status;

	@Column(name = "content_hash", length = 32, columnDefinition = "BINARY(32)")
	private byte[] contentHash;

	@Version
	@Column(name = "row_version", nullable = false)
	private long rowVersion;

	protected KnowledgeDocument() {
	}

	public KnowledgeDocument(
			Organization organization,
			OrganizationMembership curator,
			String documentKey,
			int revision,
			String title,
			String sourceReference,
			KnowledgeAccessMode accessMode) {
		this.documentId = UUID.randomUUID();
		this.organization = Objects.requireNonNull(organization, "Organization is required.");
		this.curatedByMembership = curator == null ? null : requireSameOrganization(curator, organization);
		this.documentKey = requireAsciiKey(documentKey);
		if (revision < 1) {
			throw new IllegalArgumentException("Document revision must be positive.");
		}
		this.revision = revision;
		this.title = requireText(title, "Document title", 255);
		this.sourceReference = sourceReference == null ? null : requireText(sourceReference, "Source reference", 1000);
		this.accessMode = Objects.requireNonNull(accessMode, "Access mode is required.");
		this.status = KnowledgeDocumentStatus.DRAFT;
	}

	public UUID getDocumentId() {
		return documentId;
	}

	public Organization getOrganization() {
		return organization;
	}

	public OrganizationMembership getCuratedByMembership() {
		return curatedByMembership;
	}

	public String getDocumentKey() {
		return documentKey;
	}

	public int getRevision() {
		return revision;
	}

	public String getTitle() {
		return title;
	}

	public String getSourceReference() {
		return sourceReference;
	}

	public KnowledgeAccessMode getAccessMode() {
		return accessMode;
	}

	public KnowledgeDocumentStatus getStatus() {
		return status;
	}

	public byte[] getContentHash() {
		return contentHash == null ? null : contentHash.clone();
	}

	public long getRowVersion() {
		return rowVersion;
	}

	public void updateMetadata(String title, String sourceReference, KnowledgeAccessMode accessMode) {
		if (status == KnowledgeDocumentStatus.ARCHIVED) {
			throw new IllegalStateException("Archived documents cannot be changed.");
		}
		this.title = requireText(title, "Document title", 255);
		this.sourceReference = sourceReference == null
				? null
				: requireText(sourceReference, "Source reference", 1000);
		this.accessMode = Objects.requireNonNull(accessMode, "Access mode is required.");
	}

	public void completeIngestion(byte[] contentHash) {
		if (status != KnowledgeDocumentStatus.DRAFT) {
			throw new IllegalStateException("Only draft documents can be ingested.");
		}
		this.contentHash = requireDigest(contentHash);
		this.status = KnowledgeDocumentStatus.ACTIVE;
	}

	public void archive() {
		if (status != KnowledgeDocumentStatus.ACTIVE) {
			throw new IllegalStateException("Only active documents can be archived.");
		}
		status = KnowledgeDocumentStatus.ARCHIVED;
	}

	private static OrganizationMembership requireSameOrganization(
			OrganizationMembership membership, Organization organization) {
		if (!organization.getOrganizationId().equals(membership.getOrganization().getOrganizationId())) {
			throw new IllegalArgumentException("Curator must belong to the document organization.");
		}
		return membership;
	}

	private static String requireAsciiKey(String value) {
		Objects.requireNonNull(value, "Document key is required.");
		if (value.isBlank() || value.length() > 100
				|| value.chars().anyMatch(character -> character < 0x21 || character > 0x7e)) {
			throw new IllegalArgumentException("Document key must contain 1-100 printable ASCII characters.");
		}
		return value;
	}

	private static String requireText(String value, String label, int maximumLength) {
		Objects.requireNonNull(value, label + " is required.");
		if (value.isBlank() || value.length() > maximumLength) {
			throw new IllegalArgumentException(label + " must contain 1-" + maximumLength + " characters.");
		}
		return value;
	}

	private static byte[] requireDigest(byte[] value) {
		Objects.requireNonNull(value, "Content hash is required.");
		if (value.length != 32) {
			throw new IllegalArgumentException("Content hash must be a SHA-256 digest.");
		}
		return value.clone();
	}
}
