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
		name = "approval_requests",
		uniqueConstraints = {
				@UniqueConstraint(
						name = "uq_approval_execution_binding",
						columnNames = {
								"organization_id", "approval_id", "request_id", "tool_definition_id", "policy_version"
						}),
				@UniqueConstraint(
						name = "uq_approval_idempotency",
						columnNames = { "organization_id", "requested_by_membership_id", "idempotency_key_hash" })
		})
public class ApprovalRequest {

	@Id
	@JdbcTypeCode(SqlTypes.BINARY)
	@Column(name = "approval_id", nullable = false, updatable = false, length = 16, columnDefinition = "BINARY(16)")
	private UUID approvalId;

	@JdbcTypeCode(SqlTypes.BINARY)
	@Column(name = "organization_id", nullable = false, updatable = false, length = 16,
			columnDefinition = "BINARY(16)")
	private UUID organizationId;

	@JdbcTypeCode(SqlTypes.BINARY)
	@Column(name = "request_id", nullable = false, updatable = false, length = 16, columnDefinition = "BINARY(16)")
	private UUID requestId;

	@JdbcTypeCode(SqlTypes.BINARY)
	@Column(name = "agent_run_id", updatable = false, length = 16, columnDefinition = "BINARY(16)")
	private UUID agentRunId;

	@JdbcTypeCode(SqlTypes.BINARY)
	@Column(name = "agent_definition_id", updatable = false, length = 16, columnDefinition = "BINARY(16)")
	private UUID agentDefinitionId;

	@Column(name = "config_version", updatable = false)
	private Integer configVersion;

	@JdbcTypeCode(SqlTypes.BINARY)
	@Column(name = "tool_definition_id", nullable = false, updatable = false, length = 16,
			columnDefinition = "BINARY(16)")
	private UUID toolDefinitionId;

	@Column(name = "policy_version", nullable = false, updatable = false)
	private int policyVersion;

	@JdbcTypeCode(SqlTypes.BINARY)
	@Column(name = "requested_by_membership_id", nullable = false, updatable = false, length = 16,
			columnDefinition = "BINARY(16)")
	private UUID requestedByMembershipId;

	@JdbcTypeCode(SqlTypes.BINARY)
	@Column(name = "decided_by_membership_id", length = 16, columnDefinition = "BINARY(16)")
	private UUID decidedByMembershipId;

	@JdbcTypeCode(SqlTypes.JSON)
	@Column(name = "proposed_action", nullable = false, columnDefinition = "JSON")
	private String proposedAction;

	@JdbcTypeCode(SqlTypes.BINARY)
	@Column(name = "proposal_fingerprint", nullable = false, length = 32, columnDefinition = "BINARY(32)")
	private byte[] proposalFingerprint;

	@JdbcTypeCode(SqlTypes.JSON)
	@Column(name = "policy_context", nullable = false, columnDefinition = "JSON")
	private String policyContext;

	@Enumerated(EnumType.STRING)
	@Column(name = "status", nullable = false, length = 16)
	private ApprovalStatus status;

	@JdbcTypeCode(SqlTypes.BINARY)
	@Column(name = "idempotency_key_hash", nullable = false, length = 32, columnDefinition = "BINARY(32)")
	private byte[] idempotencyKeyHash;

	@JdbcTypeCode(SqlTypes.BINARY)
	@Column(name = "request_fingerprint", nullable = false, length = 32, columnDefinition = "BINARY(32)")
	private byte[] requestFingerprint;

	@Column(name = "requested_at", nullable = false, updatable = false, columnDefinition = "DATETIME(6)")
	private Instant requestedAt;

	@Column(name = "decided_at", columnDefinition = "DATETIME(6)")
	private Instant decidedAt;

	@Column(name = "expires_at", nullable = false, updatable = false, columnDefinition = "DATETIME(6)")
	private Instant expiresAt;

	@Version
	@Column(name = "row_version", nullable = false)
	private long rowVersion;

	protected ApprovalRequest() {
	}

	public ApprovalRequest(
			UUID organizationId,
			UUID requestId,
			UUID agentRunId,
			UUID agentDefinitionId,
			Integer configVersion,
			UUID toolDefinitionId,
			int policyVersion,
			UUID requestedByMembershipId,
			String proposedAction,
			byte[] proposalFingerprint,
			String policyContext,
			byte[] idempotencyKeyHash,
			byte[] requestFingerprint,
			Instant requestedAt,
			Instant expiresAt) {
		if ((agentRunId == null) != (agentDefinitionId == null)
				|| (agentRunId == null) != (configVersion == null)) {
			throw new IllegalArgumentException("Agent run provenance must be all present or all absent.");
		}
		this.approvalId = UUID.randomUUID();
		this.organizationId = Objects.requireNonNull(organizationId);
		this.requestId = Objects.requireNonNull(requestId);
		this.agentRunId = agentRunId;
		this.agentDefinitionId = agentDefinitionId;
		this.configVersion = configVersion;
		this.toolDefinitionId = Objects.requireNonNull(toolDefinitionId);
		if (policyVersion < 1) {
			throw new IllegalArgumentException("Policy version must be positive.");
		}
		this.policyVersion = policyVersion;
		this.requestedByMembershipId = Objects.requireNonNull(requestedByMembershipId);
		this.proposedAction = Objects.requireNonNull(proposedAction);
		this.proposalFingerprint = requireDigest(proposalFingerprint);
		this.policyContext = Objects.requireNonNull(policyContext);
		this.status = ApprovalStatus.PENDING;
		this.idempotencyKeyHash = requireDigest(idempotencyKeyHash);
		this.requestFingerprint = requireDigest(requestFingerprint);
		this.requestedAt = Objects.requireNonNull(requestedAt);
		this.expiresAt = Objects.requireNonNull(expiresAt);
	}

	public UUID getApprovalId() { return approvalId; }
	public UUID getOrganizationId() { return organizationId; }
	public UUID getRequestId() { return requestId; }
	public UUID getAgentRunId() { return agentRunId; }
	public UUID getAgentDefinitionId() { return agentDefinitionId; }
	public Integer getConfigVersion() { return configVersion; }
	public UUID getToolDefinitionId() { return toolDefinitionId; }
	public int getPolicyVersion() { return policyVersion; }
	public UUID getRequestedByMembershipId() { return requestedByMembershipId; }
	public UUID getDecidedByMembershipId() { return decidedByMembershipId; }
	public String getProposedAction() { return proposedAction; }
	public byte[] getProposalFingerprint() { return proposalFingerprint.clone(); }
	public String getPolicyContext() { return policyContext; }
	public ApprovalStatus getStatus() { return status; }
	public byte[] getRequestFingerprint() { return requestFingerprint.clone(); }
	public byte[] getIdempotencyKeyHash() { return idempotencyKeyHash.clone(); }
	public Instant getRequestedAt() { return requestedAt; }
	public Instant getDecidedAt() { return decidedAt; }
	public Instant getExpiresAt() { return expiresAt; }

	public void decide(ApprovalStatus decision, UUID reviewerMembershipId, Instant at) {
		if (status != ApprovalStatus.PENDING
				|| (decision != ApprovalStatus.APPROVED && decision != ApprovalStatus.REJECTED)) {
			throw new IllegalStateException("Approval is no longer awaiting a decision.");
		}
		if (requestedByMembershipId.equals(reviewerMembershipId)) {
			throw new IllegalArgumentException("The requester cannot review their own proposal.");
		}
		status = decision;
		decidedByMembershipId = Objects.requireNonNull(reviewerMembershipId);
		decidedAt = Objects.requireNonNull(at);
	}

	public boolean expire(Instant at) {
		if ((status != ApprovalStatus.PENDING && status != ApprovalStatus.APPROVED) || at.isBefore(expiresAt)) {
			return false;
		}
		status = ApprovalStatus.EXPIRED;
		return true;
	}

	public boolean matchesRequestFingerprint(byte[] candidate) {
		return java.security.MessageDigest.isEqual(requestFingerprint, candidate);
	}

	private static byte[] requireDigest(byte[] value) {
		Objects.requireNonNull(value);
		if (value.length != 32) {
			throw new IllegalArgumentException("Digest must contain 32 bytes.");
		}
		return value.clone();
	}
}
