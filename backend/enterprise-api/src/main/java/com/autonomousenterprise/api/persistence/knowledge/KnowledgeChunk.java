package com.autonomousenterprise.api.persistence.knowledge;

import com.autonomousenterprise.api.persistence.identity.Organization;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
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
		name = "knowledge_chunks",
		uniqueConstraints = {
				@UniqueConstraint(
						name = "uq_knowledge_chunk_org_id",
						columnNames = { "organization_id", "chunk_id" }),
				@UniqueConstraint(
						name = "uq_knowledge_chunk_document_number",
						columnNames = { "organization_id", "document_id", "chunk_number" })
		})
public class KnowledgeChunk {

	@Id
	@JdbcTypeCode(SqlTypes.BINARY)
	@Column(name = "chunk_id", nullable = false, updatable = false, length = 16, columnDefinition = "BINARY(16)")
	private UUID chunkId;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(
			name = "organization_id",
			nullable = false,
			updatable = false,
			columnDefinition = "BINARY(16)",
			foreignKey = @ForeignKey(name = "fk_knowledge_chunk_organization"))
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
	}, foreignKey = @ForeignKey(name = "fk_knowledge_chunk_document"))
	private KnowledgeDocument document;

	@Column(name = "chunk_number", nullable = false)
	private int chunkNumber;

	@Column(name = "content", nullable = false, columnDefinition = "TEXT")
	private String content;

	@Column(name = "content_hash", nullable = false, length = 32, columnDefinition = "BINARY(32)")
	private byte[] contentHash;

	@Column(name = "created_at", nullable = false, updatable = false, columnDefinition = "DATETIME(6)")
	private Instant createdAt;

	protected KnowledgeChunk() {
	}

	public KnowledgeChunk(
			Organization organization,
			KnowledgeDocument document,
			int chunkNumber,
			String content,
			byte[] contentHash) {
		this.chunkId = UUID.randomUUID();
		this.organization = Objects.requireNonNull(organization, "Organization is required.");
		this.document = requireSameOrganization(document, organization);
		if (chunkNumber < 1) {
			throw new IllegalArgumentException("Chunk number must be positive.");
		}
		this.chunkNumber = chunkNumber;
		this.content = Objects.requireNonNull(content, "Chunk content is required.");
		this.contentHash = requireDigest(contentHash);
		this.createdAt = Instant.now();
	}

	public UUID getChunkId() {
		return chunkId;
	}

	public Organization getOrganization() {
		return organization;
	}

	public KnowledgeDocument getDocument() {
		return document;
	}

	public int getChunkNumber() {
		return chunkNumber;
	}

	public String getContent() {
		return content;
	}

	public byte[] getContentHash() {
		return contentHash.clone();
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	private static KnowledgeDocument requireSameOrganization(
			KnowledgeDocument document, Organization organization) {
		Objects.requireNonNull(document, "Document is required.");
		if (!organization.getOrganizationId().equals(document.getOrganization().getOrganizationId())) {
			throw new IllegalArgumentException("Chunk document must belong to the same organization.");
		}
		return document;
	}

	private static byte[] requireDigest(byte[] value) {
		Objects.requireNonNull(value, "Chunk hash is required.");
		if (value.length != 32) {
			throw new IllegalArgumentException("Chunk hash must be a SHA-256 digest.");
		}
		return value.clone();
	}
}
