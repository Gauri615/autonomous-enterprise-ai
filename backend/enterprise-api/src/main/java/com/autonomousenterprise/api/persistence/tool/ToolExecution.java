package com.autonomousenterprise.api.persistence.tool;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(
		name = "tool_executions",
		uniqueConstraints = {
				@UniqueConstraint(name = "uq_tool_execution_approval", columnNames = { "organization_id", "approval_id" }),
				@UniqueConstraint(
						name = "uq_tool_execution_idempotency",
						columnNames = { "organization_id", "executed_by_membership_id", "idempotency_key_hash" })
		})
public class ToolExecution {

	@Id
	@JdbcTypeCode(SqlTypes.BINARY)
	@Column(name = "execution_id", nullable = false, updatable = false, length = 16, columnDefinition = "BINARY(16)")
	private UUID executionId;

	@JdbcTypeCode(SqlTypes.BINARY)
	@Column(name = "organization_id", nullable = false, updatable = false, length = 16,
			columnDefinition = "BINARY(16)")
	private UUID organizationId;

	@JdbcTypeCode(SqlTypes.BINARY)
	@Column(name = "approval_id", nullable = false, updatable = false, length = 16, columnDefinition = "BINARY(16)")
	private UUID approvalId;

	@JdbcTypeCode(SqlTypes.BINARY)
	@Column(name = "request_id", nullable = false, updatable = false, length = 16, columnDefinition = "BINARY(16)")
	private UUID requestId;

	@JdbcTypeCode(SqlTypes.BINARY)
	@Column(name = "tool_definition_id", nullable = false, updatable = false, length = 16,
			columnDefinition = "BINARY(16)")
	private UUID toolDefinitionId;

	@Column(name = "policy_version", nullable = false, updatable = false)
	private int policyVersion;

	@JdbcTypeCode(SqlTypes.BINARY)
	@Column(name = "executed_by_membership_id", nullable = false, updatable = false, length = 16,
			columnDefinition = "BINARY(16)")
	private UUID executedByMembershipId;

	@Column(name = "correlation_id", nullable = false, updatable = false, length = 128)
	private String correlationId;

	@Enumerated(EnumType.STRING)
	@Column(name = "status", nullable = false, length = 16)
	private ToolExecutionStatus status;

	@JdbcTypeCode(SqlTypes.BINARY)
	@Column(name = "idempotency_key_hash", nullable = false, length = 32, columnDefinition = "BINARY(32)")
	private byte[] idempotencyKeyHash;

	@JdbcTypeCode(SqlTypes.BINARY)
	@Column(name = "request_fingerprint", nullable = false, length = 32, columnDefinition = "BINARY(32)")
	private byte[] requestFingerprint;

	@JdbcTypeCode(SqlTypes.JSON)
	@Column(name = "result_metadata", columnDefinition = "JSON")
	private String resultMetadata;

	@Column(name = "started_at", nullable = false, updatable = false, columnDefinition = "DATETIME(6)")
	private Instant startedAt;

	@Column(name = "completed_at", columnDefinition = "DATETIME(6)")
	private Instant completedAt;

	@Version
	@Column(name = "row_version", nullable = false)
	private long rowVersion;

	protected ToolExecution() {
	}

	public ToolExecution(
			UUID organizationId,
			UUID approvalId,
			UUID requestId,
			UUID toolDefinitionId,
			int policyVersion,
			UUID executedByMembershipId,
			String correlationId,
			byte[] idempotencyKeyHash,
			byte[] requestFingerprint,
			Instant startedAt) {
		this.executionId = UUID.randomUUID();
		this.organizationId = Objects.requireNonNull(organizationId);
		this.approvalId = Objects.requireNonNull(approvalId);
		this.requestId = Objects.requireNonNull(requestId);
		this.toolDefinitionId = Objects.requireNonNull(toolDefinitionId);
		if (policyVersion < 1) {
			throw new IllegalArgumentException("Policy version must be positive.");
		}
		this.policyVersion = policyVersion;
		this.executedByMembershipId = Objects.requireNonNull(executedByMembershipId);
		if (correlationId == null || correlationId.isBlank() || correlationId.length() > 128) {
			throw new IllegalArgumentException("Correlation ID is invalid.");
		}
		this.correlationId = correlationId;
		this.idempotencyKeyHash = requireDigest(idempotencyKeyHash);
		this.requestFingerprint = requireDigest(requestFingerprint);
		this.startedAt = Objects.requireNonNull(startedAt);
		this.status = ToolExecutionStatus.PENDING;
	}

	public UUID getExecutionId() { return executionId; }
	public UUID getOrganizationId() { return organizationId; }
	public UUID getApprovalId() { return approvalId; }
	public UUID getRequestId() { return requestId; }
	public UUID getToolDefinitionId() { return toolDefinitionId; }
	public int getPolicyVersion() { return policyVersion; }
	public UUID getExecutedByMembershipId() { return executedByMembershipId; }
	public String getCorrelationId() { return correlationId; }
	public ToolExecutionStatus getStatus() { return status; }
	public String getResultMetadata() { return resultMetadata; }
	public Instant getStartedAt() { return startedAt; }
	public Instant getCompletedAt() { return completedAt; }
	public boolean matchesIdempotencyKeyHash(byte[] candidate) {
		return java.security.MessageDigest.isEqual(idempotencyKeyHash, candidate);
	}
	public boolean matchesRequestFingerprint(byte[] candidate) {
		return java.security.MessageDigest.isEqual(requestFingerprint, candidate);
	}

	public void begin() {
		if (status != ToolExecutionStatus.PENDING) {
			throw new IllegalStateException("Only a pending execution can begin.");
		}
		status = ToolExecutionStatus.RUNNING;
	}

	public void complete(String result, Instant at) {
		if (status != ToolExecutionStatus.RUNNING) {
			throw new IllegalStateException("Only a running execution can complete.");
		}
		resultMetadata = Objects.requireNonNull(result);
		completedAt = Objects.requireNonNull(at);
		status = ToolExecutionStatus.COMPLETED;
	}

	public void fail(Instant at) {
		if (status != ToolExecutionStatus.RUNNING) {
			throw new IllegalStateException("Only a running execution can fail.");
		}
		completedAt = Objects.requireNonNull(at);
		status = ToolExecutionStatus.FAILED;
	}

	private static byte[] requireDigest(byte[] value) {
		Objects.requireNonNull(value);
		if (value.length != 32) {
			throw new IllegalArgumentException("Digest must contain 32 bytes.");
		}
		return value.clone();
	}
}
