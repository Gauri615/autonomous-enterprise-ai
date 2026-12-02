package com.autonomousenterprise.api.persistence.agent;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.io.Serializable;
import java.util.Objects;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Embeddable
public class AgentEventId implements Serializable {

	@JdbcTypeCode(SqlTypes.BINARY)
	@Column(name = "organization_id", nullable = false, length = 16, columnDefinition = "BINARY(16)")
	private UUID organizationId;

	@JdbcTypeCode(SqlTypes.BINARY)
	@Column(name = "agent_run_id", nullable = false, length = 16, columnDefinition = "BINARY(16)")
	private UUID agentRunId;

	@Column(name = "sequence_number", nullable = false)
	private int sequenceNumber;

	protected AgentEventId() {
	}

	public AgentEventId(UUID organizationId, UUID agentRunId, int sequenceNumber) {
		this.organizationId = Objects.requireNonNull(organizationId);
		this.agentRunId = Objects.requireNonNull(agentRunId);
		if (sequenceNumber < 1) {
			throw new IllegalArgumentException("Event sequence number must be positive.");
		}
		this.sequenceNumber = sequenceNumber;
	}

	@Override
	public boolean equals(Object other) {
		if (this == other) {
			return true;
		}
		if (!(other instanceof AgentEventId that)) {
			return false;
		}
		return sequenceNumber == that.sequenceNumber
				&& organizationId.equals(that.organizationId)
				&& agentRunId.equals(that.agentRunId);
	}

	@Override
	public int hashCode() {
		return Objects.hash(organizationId, agentRunId, sequenceNumber);
	}
}
