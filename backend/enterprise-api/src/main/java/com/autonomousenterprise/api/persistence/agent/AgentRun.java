package com.autonomousenterprise.api.persistence.agent;

import com.autonomousenterprise.api.persistence.identity.AuditedUuidEntity;
import com.autonomousenterprise.api.persistence.identity.Organization;
import com.autonomousenterprise.api.persistence.identity.OrganizationMembership;
import com.autonomousenterprise.api.persistence.support.SupportRequest;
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
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(
		name = "agent_runs",
		uniqueConstraints = {
				@UniqueConstraint(
						name = "uq_agent_run_org_id",
						columnNames = { "organization_id", "agent_run_id" }),
				@UniqueConstraint(
						name = "uq_agent_run_provenance",
						columnNames = {
								"organization_id",
								"agent_run_id",
								"request_id",
								"agent_definition_id",
								"config_version"
						}),
				@UniqueConstraint(
						name = "uq_agent_run_idempotency",
						columnNames = {
								"organization_id",
								"requested_by_membership_id",
								"idempotency_key_hash"
						})
		})
public class AgentRun extends AuditedUuidEntity {

	@Id
	@JdbcTypeCode(SqlTypes.BINARY)
	@Column(name = "agent_run_id", nullable = false, updatable = false, length = 16,
			columnDefinition = "BINARY(16)")
	private UUID agentRunId;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(
			name = "organization_id",
			nullable = false,
			updatable = false,
			columnDefinition = "BINARY(16)",
			foreignKey = @ForeignKey(name = "fk_agent_run_organization"))
	private Organization organization;

	@Column(name = "request_id", nullable = false, updatable = false, length = 16, columnDefinition = "BINARY(16)")
	@JdbcTypeCode(SqlTypes.BINARY)
	private UUID requestId;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumns(value = {
			@JoinColumn(
					name = "organization_id",
					referencedColumnName = "organization_id",
					insertable = false,
					updatable = false),
			@JoinColumn(
					name = "request_id",
					referencedColumnName = "request_id",
					insertable = false,
					updatable = false,
					columnDefinition = "BINARY(16)")
	}, foreignKey = @ForeignKey(name = "fk_agent_run_request"))
	private SupportRequest supportRequest;

	@Column(
			name = "requested_by_membership_id",
			nullable = false,
			updatable = false,
			length = 16,
			columnDefinition = "BINARY(16)")
	@JdbcTypeCode(SqlTypes.BINARY)
	private UUID requestedByMembershipId;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumns(value = {
			@JoinColumn(
					name = "organization_id",
					referencedColumnName = "organization_id",
					insertable = false,
					updatable = false),
			@JoinColumn(
					name = "requested_by_membership_id",
					referencedColumnName = "membership_id",
					insertable = false,
					updatable = false,
					columnDefinition = "BINARY(16)")
	}, foreignKey = @ForeignKey(name = "fk_agent_run_requester"))
	private OrganizationMembership requestedBy;

	@Column(
			name = "agent_definition_id",
			nullable = false,
			updatable = false,
			length = 16,
			columnDefinition = "BINARY(16)")
	@JdbcTypeCode(SqlTypes.BINARY)
	private UUID agentDefinitionId;

	@Column(name = "config_version", nullable = false, updatable = false)
	private int configVersion;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumns(value = {
			@JoinColumn(
					name = "organization_id",
					referencedColumnName = "organization_id",
					insertable = false,
					updatable = false),
			@JoinColumn(
					name = "agent_definition_id",
					referencedColumnName = "agent_definition_id",
					insertable = false,
					updatable = false,
					columnDefinition = "BINARY(16)"),
			@JoinColumn(
					name = "config_version",
					referencedColumnName = "config_version",
					insertable = false,
					updatable = false)
	}, foreignKey = @ForeignKey(name = "fk_agent_run_configuration"))
	private OrganizationAgentConfig configuration;

	@Column(name = "correlation_id", nullable = false, updatable = false, length = 128)
	private String correlationId;

	@Enumerated(EnumType.STRING)
	@Column(name = "status", nullable = false, length = 16, columnDefinition = "VARCHAR(16)")
	private AgentRunStatus status;

	@Column(name = "idempotency_key_hash", length = 32, columnDefinition = "BINARY(32)")
	private byte[] idempotencyKeyHash;

	@Column(name = "request_fingerprint", length = 32, columnDefinition = "BINARY(32)")
	private byte[] requestFingerprint;

	@JdbcTypeCode(SqlTypes.JSON)
	@Column(name = "result_metadata", columnDefinition = "JSON")
	private String resultMetadata;

	@JdbcTypeCode(SqlTypes.BINARY)
	@Column(name = "result_message_id", length = 16, columnDefinition = "BINARY(16)")
	private UUID resultMessageId;

	@Column(name = "started_at", columnDefinition = "DATETIME(6)")
	private Instant startedAt;

	@Column(name = "completed_at", columnDefinition = "DATETIME(6)")
	private Instant completedAt;

	@Version
	@Column(name = "row_version", nullable = false)
	private long rowVersion;

	protected AgentRun() {
	}

	public AgentRun(
			Organization organization,
			SupportRequest supportRequest,
			OrganizationMembership requestedBy,
			OrganizationAgentConfig configuration,
			String correlationId,
			byte[] idempotencyKeyHash,
			byte[] requestFingerprint) {
		this.agentRunId = UUID.randomUUID();
		this.organization = Objects.requireNonNull(organization);
		this.supportRequest = Objects.requireNonNull(supportRequest);
		this.requestedBy = Objects.requireNonNull(requestedBy);
		this.configuration = Objects.requireNonNull(configuration);
		requireSameOrganization(organization, supportRequest.getOrganization(), "Request");
		requireSameOrganization(organization, requestedBy.getOrganization(), "Requester");
		requireSameOrganization(organization, configurationOrganization(configuration), "Configuration");
		this.requestId = supportRequest.getRequestId();
		this.requestedByMembershipId = requestedBy.getMembershipId();
		this.agentDefinitionId = configuration.getAgentDefinition().getAgentDefinitionId();
		this.configVersion = configuration.getId().getConfigVersion();
		this.correlationId = requireCorrelationId(correlationId);
		this.idempotencyKeyHash = requireDigest(idempotencyKeyHash, "Idempotency key hash");
		this.requestFingerprint = requireDigest(requestFingerprint, "Request fingerprint");
		this.status = AgentRunStatus.PENDING;
	}

	public UUID getAgentRunId() {
		return agentRunId;
	}

	public UUID getOrganizationId() {
		return organization.getOrganizationId();
	}

	public SupportRequest getSupportRequest() {
		return supportRequest;
	}

	public UUID getRequestId() {
		return requestId;
	}

	public UUID getRequestedByMembershipId() {
		return requestedByMembershipId;
	}

	public UUID getAgentDefinitionId() {
		return agentDefinitionId;
	}

	public int getConfigVersion() {
		return configVersion;
	}

	public String getCorrelationId() {
		return correlationId;
	}

	public AgentRunStatus getStatus() {
		return status;
	}

	public String getResultMetadata() {
		return resultMetadata;
	}

	public UUID getResultMessageId() {
		return resultMessageId;
	}

	public Instant getStartedAt() {
		return startedAt;
	}

	public Instant getCompletedAt() {
		return completedAt;
	}

	public byte[] getIdempotencyKeyHash() {
		return idempotencyKeyHash == null ? null : idempotencyKeyHash.clone();
	}

	public byte[] getRequestFingerprint() {
		return requestFingerprint == null ? null : requestFingerprint.clone();
	}

	public void beginAttempt(Instant at) {
		Objects.requireNonNull(at);
		if (status != AgentRunStatus.PENDING && status != AgentRunStatus.FAILED) {
			throw new IllegalStateException("Only pending or failed runs can begin an attempt.");
		}
		status = AgentRunStatus.RUNNING;
		if (startedAt == null) {
			startedAt = at;
		}
		completedAt = null;
		resultMetadata = null;
		resultMessageId = null;
	}

	public void complete(String metadata, UUID messageId, Instant at) {
		if (status != AgentRunStatus.RUNNING) {
			throw new IllegalStateException("Only a running agent run can complete.");
		}
		resultMetadata = Objects.requireNonNull(metadata);
		resultMessageId = Objects.requireNonNull(messageId);
		completedAt = Objects.requireNonNull(at);
		status = AgentRunStatus.COMPLETED;
	}

	public void fail(Instant at) {
		if (status != AgentRunStatus.RUNNING) {
			throw new IllegalStateException("Only a running agent run can fail.");
		}
		completedAt = Objects.requireNonNull(at);
		status = AgentRunStatus.FAILED;
	}

	private static Organization configurationOrganization(OrganizationAgentConfig config) {
		try {
			return config.getOrganization();
		}
		catch (IllegalStateException exception) {
			throw new IllegalArgumentException("Agent configuration organization is required.", exception);
		}
	}

	private static void requireSameOrganization(Organization expected, Organization actual, String label) {
		if (!expected.getOrganizationId().equals(actual.getOrganizationId())) {
			throw new IllegalArgumentException(label + " must belong to this organization.");
		}
	}

	private static String requireCorrelationId(String value) {
		Objects.requireNonNull(value);
		if (value.isBlank() || value.length() > 128) {
			throw new IllegalArgumentException("Correlation ID must contain 1-128 characters.");
		}
		return value;
	}

	private static byte[] requireDigest(byte[] value, String label) {
		Objects.requireNonNull(value, label + " is required.");
		if (value.length != 32) {
			throw new IllegalArgumentException(label + " must be a SHA-256 digest.");
		}
		return value.clone();
	}
}
