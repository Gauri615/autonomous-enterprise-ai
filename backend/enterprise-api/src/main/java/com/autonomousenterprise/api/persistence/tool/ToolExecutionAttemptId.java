package com.autonomousenterprise.api.persistence.tool;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.io.Serializable;
import java.util.Objects;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Embeddable
public class ToolExecutionAttemptId implements Serializable {

	@JdbcTypeCode(SqlTypes.BINARY)
	@Column(name = "organization_id", nullable = false, length = 16, columnDefinition = "BINARY(16)")
	private UUID organizationId;

	@JdbcTypeCode(SqlTypes.BINARY)
	@Column(name = "execution_id", nullable = false, length = 16, columnDefinition = "BINARY(16)")
	private UUID executionId;

	@Column(name = "attempt_number", nullable = false)
	private int attemptNumber;

	protected ToolExecutionAttemptId() {
	}

	public ToolExecutionAttemptId(UUID organizationId, UUID executionId, int attemptNumber) {
		this.organizationId = Objects.requireNonNull(organizationId);
		this.executionId = Objects.requireNonNull(executionId);
		if (attemptNumber < 1) {
			throw new IllegalArgumentException("Attempt number must be positive.");
		}
		this.attemptNumber = attemptNumber;
	}

	public UUID getOrganizationId() { return organizationId; }
	public UUID getExecutionId() { return executionId; }
	public int getAttemptNumber() { return attemptNumber; }

	@Override
	public boolean equals(Object other) {
		if (this == other) {
			return true;
		}
		if (!(other instanceof ToolExecutionAttemptId that)) {
			return false;
		}
		return attemptNumber == that.attemptNumber
				&& organizationId.equals(that.organizationId)
				&& executionId.equals(that.executionId);
	}

	@Override
	public int hashCode() {
		return Objects.hash(organizationId, executionId, attemptNumber);
	}
}
