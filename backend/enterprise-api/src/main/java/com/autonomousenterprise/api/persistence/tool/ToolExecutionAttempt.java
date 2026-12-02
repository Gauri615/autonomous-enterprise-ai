package com.autonomousenterprise.api.persistence.tool;

import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Objects;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "tool_execution_attempts")
public class ToolExecutionAttempt {

	@EmbeddedId
	private ToolExecutionAttemptId id;

	@Column(name = "outcome", nullable = false, length = 32)
	private String outcome;

	@Column(name = "error_code", length = 48)
	private String errorCode;

	@JdbcTypeCode(SqlTypes.JSON)
	@Column(name = "result_metadata", columnDefinition = "JSON")
	private String resultMetadata;

	@Column(name = "started_at", nullable = false, updatable = false, columnDefinition = "DATETIME(6)")
	private Instant startedAt;

	@Column(name = "completed_at", columnDefinition = "DATETIME(6)")
	private Instant completedAt;

	protected ToolExecutionAttempt() {
	}

	public ToolExecutionAttempt(
			ToolExecution execution,
			int attemptNumber,
			String outcome,
			String errorCode,
			String resultMetadata,
			Instant startedAt,
			Instant completedAt) {
		this.id = new ToolExecutionAttemptId(
				execution.getOrganizationId(), execution.getExecutionId(), attemptNumber);
		this.outcome = Objects.requireNonNull(outcome);
		this.errorCode = errorCode;
		this.resultMetadata = resultMetadata;
		this.startedAt = Objects.requireNonNull(startedAt);
		this.completedAt = completedAt;
	}
}
