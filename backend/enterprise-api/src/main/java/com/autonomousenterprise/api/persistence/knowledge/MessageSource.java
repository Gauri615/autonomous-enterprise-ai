package com.autonomousenterprise.api.persistence.knowledge;

import com.autonomousenterprise.api.persistence.support.RequestMessage;
import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinColumns;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.Instant;
import java.util.Objects;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(
		name = "message_sources",
		uniqueConstraints = @UniqueConstraint(
				name = "uq_message_source_rank",
				columnNames = { "organization_id", "message_id", "source_rank" }))
public class MessageSource {

	@EmbeddedId
	private MessageSourceId id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumns(value = {
			@JoinColumn(
					name = "organization_id",
					referencedColumnName = "organization_id",
					insertable = false,
					updatable = false),
			@JoinColumn(
					name = "message_id",
					referencedColumnName = "message_id",
					insertable = false,
					updatable = false,
					columnDefinition = "BINARY(16)")
	}, foreignKey = @ForeignKey(name = "fk_message_source_message"))
	private RequestMessage message;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumns(value = {
			@JoinColumn(
					name = "organization_id",
					referencedColumnName = "organization_id",
					insertable = false,
					updatable = false),
			@JoinColumn(
					name = "chunk_id",
					referencedColumnName = "chunk_id",
					insertable = false,
					updatable = false,
					columnDefinition = "BINARY(16)")
	}, foreignKey = @ForeignKey(name = "fk_message_source_chunk"))
	private KnowledgeChunk chunk;

	@Column(name = "source_rank", nullable = false)
	private int sourceRank;

	@Column(name = "created_at", nullable = false, updatable = false, columnDefinition = "DATETIME(6)")
	private Instant createdAt;

	protected MessageSource() {
	}

	public MessageSource(RequestMessage message, KnowledgeChunk chunk, int sourceRank, Instant createdAt) {
		this.message = Objects.requireNonNull(message, "Message is required.");
		this.chunk = Objects.requireNonNull(chunk, "Knowledge chunk is required.");
		if (!message.getOrganization().getOrganizationId()
				.equals(chunk.getOrganization().getOrganizationId())) {
			throw new IllegalArgumentException("Message source must remain in one organization.");
		}
		if (sourceRank < 1) {
			throw new IllegalArgumentException("Source rank must be positive.");
		}
		this.id = new MessageSourceId(
				message.getOrganization().getOrganizationId(), message.getMessageId(), chunk.getChunkId());
		this.sourceRank = sourceRank;
		this.createdAt = Objects.requireNonNull(createdAt, "Creation time is required.");
	}

	public MessageSourceId getId() {
		return id;
	}

	public RequestMessage getMessage() {
		return message;
	}

	public KnowledgeChunk getChunk() {
		return chunk;
	}

	public int getSourceRank() {
		return sourceRank;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}
}
