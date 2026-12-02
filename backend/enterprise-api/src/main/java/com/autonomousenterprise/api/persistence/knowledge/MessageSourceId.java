package com.autonomousenterprise.api.persistence.knowledge;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.io.Serializable;
import java.util.Objects;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Embeddable
public class MessageSourceId implements Serializable {

	@JdbcTypeCode(SqlTypes.BINARY)
	@Column(name = "organization_id", nullable = false, length = 16, columnDefinition = "BINARY(16)")
	private UUID organizationId;

	@JdbcTypeCode(SqlTypes.BINARY)
	@Column(name = "message_id", nullable = false, length = 16, columnDefinition = "BINARY(16)")
	private UUID messageId;

	@JdbcTypeCode(SqlTypes.BINARY)
	@Column(name = "chunk_id", nullable = false, length = 16, columnDefinition = "BINARY(16)")
	private UUID chunkId;

	protected MessageSourceId() {
	}

	public MessageSourceId(UUID organizationId, UUID messageId, UUID chunkId) {
		this.organizationId = Objects.requireNonNull(organizationId, "Organization ID is required.");
		this.messageId = Objects.requireNonNull(messageId, "Message ID is required.");
		this.chunkId = Objects.requireNonNull(chunkId, "Chunk ID is required.");
	}

	public UUID getOrganizationId() {
		return organizationId;
	}

	public UUID getMessageId() {
		return messageId;
	}

	public UUID getChunkId() {
		return chunkId;
	}

	@Override
	public boolean equals(Object other) {
		if (this == other) {
			return true;
		}
		if (!(other instanceof MessageSourceId that)) {
			return false;
		}
		return Objects.equals(organizationId, that.organizationId)
				&& Objects.equals(messageId, that.messageId)
				&& Objects.equals(chunkId, that.chunkId);
	}

	@Override
	public int hashCode() {
		return Objects.hash(organizationId, messageId, chunkId);
	}
}
