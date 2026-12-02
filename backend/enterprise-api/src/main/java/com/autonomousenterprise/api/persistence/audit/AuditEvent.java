package com.autonomousenterprise.api.persistence.audit;

import com.autonomousenterprise.api.persistence.identity.Organization;
import com.autonomousenterprise.api.persistence.identity.OrganizationMembership;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinColumns;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PreRemove;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "audit_events")
public class AuditEvent {

	@Id
	@JdbcTypeCode(SqlTypes.BINARY)
	@Column(name = "audit_event_id", nullable = false, updatable = false, length = 16,
			columnDefinition = "BINARY(16)")
	private UUID auditEventId;

	@Column(name = "scope_kind", nullable = false, length = 16)
	private String scopeKind;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(
			name = "organization_id",
			columnDefinition = "BINARY(16)",
			foreignKey = @ForeignKey(name = "fk_audit_event_organization"))
	private Organization organization;

	@Column(name = "actor_kind", nullable = false, length = 32)
	private String actorKind;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumns(value = {
			@JoinColumn(
					name = "organization_id",
					referencedColumnName = "organization_id",
					insertable = false,
					updatable = false),
			@JoinColumn(
					name = "actor_membership_id",
					referencedColumnName = "membership_id",
					columnDefinition = "BINARY(16)")
	}, foreignKey = @ForeignKey(name = "fk_audit_event_actor_membership"))
	private OrganizationMembership actorMembership;

	@JdbcTypeCode(SqlTypes.BINARY)
	@Column(name = "actor_identity_principal_id", length = 16, columnDefinition = "BINARY(16)")
	private UUID actorIdentityPrincipalId;

	@Column(name = "actor_service_key", length = 64)
	private String actorServiceKey;

	@Column(name = "event_type", nullable = false, length = 100)
	private String eventType;

	@Column(name = "outcome", nullable = false, length = 16)
	private String outcome;

	@Column(name = "correlation_id", nullable = false, length = 128)
	private String correlationId;

	@Column(name = "occurred_at", nullable = false, updatable = false, columnDefinition = "DATETIME(6)")
	private Instant occurredAt;

	@JdbcTypeCode(SqlTypes.JSON)
	@Column(name = "metadata", columnDefinition = "JSON")
	private String metadata;

	@JdbcTypeCode(SqlTypes.BINARY)
	@Column(name = "request_id", length = 16, columnDefinition = "BINARY(16)")
	private UUID requestId;

	@JdbcTypeCode(SqlTypes.BINARY)
	@Column(name = "agent_run_id", length = 16, columnDefinition = "BINARY(16)")
	private UUID agentRunId;

	@JdbcTypeCode(SqlTypes.BINARY)
	@Column(name = "agent_definition_id", length = 16, columnDefinition = "BINARY(16)")
	private UUID agentDefinitionId;

	@Column(name = "config_version")
	private Integer configVersion;

	@JdbcTypeCode(SqlTypes.BINARY)
	@Column(name = "resource_identity_principal_id", length = 16, columnDefinition = "BINARY(16)")
	private UUID resourceIdentityPrincipalId;

	@JdbcTypeCode(SqlTypes.BINARY)
	@Column(name = "membership_role_id", length = 16, columnDefinition = "BINARY(16)")
	private UUID membershipRoleId;

	@JdbcTypeCode(SqlTypes.BINARY)
	@Column(name = "role_permission_id", length = 16, columnDefinition = "BINARY(16)")
	private UUID rolePermissionId;

	@JdbcTypeCode(SqlTypes.BINARY)
	@Column(name = "document_id", length = 16, columnDefinition = "BINARY(16)")
	private UUID documentId;

	@JdbcTypeCode(SqlTypes.BINARY)
	@Column(name = "chunk_id", length = 16, columnDefinition = "BINARY(16)")
	private UUID chunkId;

	@JdbcTypeCode(SqlTypes.BINARY)
	@Column(name = "document_role_grant_id", length = 16, columnDefinition = "BINARY(16)")
	private UUID documentRoleGrantId;

	@JdbcTypeCode(SqlTypes.BINARY)
	@Column(name = "document_user_grant_id", length = 16, columnDefinition = "BINARY(16)")
	private UUID documentUserGrantId;

	@JdbcTypeCode(SqlTypes.BINARY)
	@Column(name = "tool_definition_id", length = 16, columnDefinition = "BINARY(16)")
	private UUID toolDefinitionId;

	@Column(name = "policy_version")
	private Integer policyVersion;

	@JdbcTypeCode(SqlTypes.BINARY)
	@Column(name = "approval_id", length = 16, columnDefinition = "BINARY(16)")
	private UUID approvalId;

	@JdbcTypeCode(SqlTypes.BINARY)
	@Column(name = "execution_id", length = 16, columnDefinition = "BINARY(16)")
	private UUID executionId;

	@Column(name = "execution_attempt_number")
	private Integer executionAttemptNumber;

	protected AuditEvent() {
	}

	private AuditEvent(
			Organization organization,
			OrganizationMembership actorMembership,
			String actorServiceKey,
			String eventType,
			String outcome,
			String correlationId,
			String metadata,
			UUID requestId,
			UUID agentRunId,
			UUID agentDefinitionId,
			Integer configVersion,
			UUID resourceIdentityPrincipalId,
			UUID membershipRoleId,
			UUID rolePermissionId,
			UUID documentId,
			UUID chunkId,
			UUID documentRoleGrantId,
			UUID documentUserGrantId,
			UUID toolDefinitionId,
			Integer policyVersion,
			UUID approvalId,
			UUID executionId,
			Integer executionAttemptNumber,
			Instant occurredAt) {
		this.auditEventId = UUID.randomUUID();
			this.scopeKind = organization == null ? "PLATFORM" : "TENANT";
			this.organization = organization;
			if (organization == null && actorMembership != null) {
				throw new IllegalArgumentException("Platform audit events cannot use a tenant membership actor.");
			}
		if ((actorMembership == null) == (actorServiceKey == null)) {
			throw new IllegalArgumentException("Exactly one audit actor must be supplied.");
		}
		if (actorMembership != null
				&& !organization.getOrganizationId().equals(
						actorMembership.getOrganization().getOrganizationId())) {
			throw new IllegalArgumentException("Audit actor must belong to this organization.");
		}
		this.actorMembership = actorMembership;
		this.actorKind = actorMembership == null ? "SERVICE" : "MEMBERSHIP";
		this.actorServiceKey = actorServiceKey;
		this.eventType = requireText(eventType, 100, "Event type");
		this.outcome = requireText(outcome, 16, "Outcome");
		this.correlationId = requireText(correlationId, 128, "Correlation ID");
		this.metadata = metadata;
		this.requestId = requestId;
		this.agentRunId = agentRunId;
		this.agentDefinitionId = agentDefinitionId;
		this.configVersion = configVersion;
		this.resourceIdentityPrincipalId = resourceIdentityPrincipalId;
		this.membershipRoleId = membershipRoleId;
		this.rolePermissionId = rolePermissionId;
		this.documentId = documentId;
		this.chunkId = chunkId;
		this.documentRoleGrantId = documentRoleGrantId;
		this.documentUserGrantId = documentUserGrantId;
		this.toolDefinitionId = toolDefinitionId;
		this.policyVersion = policyVersion;
		this.approvalId = approvalId;
		this.executionId = executionId;
		this.executionAttemptNumber = executionAttemptNumber;
		this.occurredAt = Objects.requireNonNull(occurredAt);
		if ((agentDefinitionId == null) != (configVersion == null)) {
			throw new IllegalArgumentException("Agent configuration audit reference must be complete.");
		}
		if ((toolDefinitionId == null) != (policyVersion == null)) {
			throw new IllegalArgumentException("Tool policy audit reference must be complete.");
		}
		if ((executionId == null) != (executionAttemptNumber == null)) {
			throw new IllegalArgumentException("Tool execution attempt reference must be complete.");
		}
		if (actorServiceKey != null && actorServiceKey.length() > 64) {
			throw new IllegalArgumentException("Service key is too long.");
		}
	}

	private AuditEvent(
			UUID actorIdentityPrincipalId,
			String eventType,
			String outcome,
			String correlationId,
			String metadata,
			UUID resourceIdentityPrincipalId,
			Instant occurredAt) {
		this.auditEventId = UUID.randomUUID();
		this.scopeKind = "PLATFORM";
		this.actorKind = "IDENTITY_PRINCIPAL";
		this.actorIdentityPrincipalId = Objects.requireNonNull(
				actorIdentityPrincipalId, "Identity principal actor is required.");
		this.eventType = requireText(eventType, 100, "Event type");
		this.outcome = requireText(outcome, 16, "Outcome");
		this.correlationId = requireText(correlationId, 128, "Correlation ID");
		this.metadata = metadata;
		this.resourceIdentityPrincipalId = resourceIdentityPrincipalId;
		this.occurredAt = Objects.requireNonNull(occurredAt);
	}

	public static AuditEvent forMembership(
			Organization organization,
			OrganizationMembership actor,
			String eventType,
			String outcome,
			String correlationId,
			String metadata,
			UUID requestId,
			UUID agentRunId,
			UUID agentDefinitionId,
			Integer configVersion,
			Instant occurredAt) {
		return new AuditEvent(
				organization, actor, null, eventType, outcome, correlationId, metadata,
				requestId, agentRunId, agentDefinitionId, configVersion,
				null, null, null, null, null, null, null, null, null, null, null, null, occurredAt);
	}

	public static AuditEvent forService(
			Organization organization,
			String serviceKey,
			String eventType,
			String outcome,
			String correlationId,
			String metadata,
			UUID requestId,
			UUID agentRunId,
			Instant occurredAt) {
		return new AuditEvent(
				organization, null, serviceKey, eventType, outcome, correlationId, metadata,
				requestId, agentRunId, null, null,
				null, null, null, null, null, null, null, null, null, null, null, null, occurredAt);
	}

	public static AuditEvent forMembershipResource(
			Organization organization,
			OrganizationMembership actor,
			String eventType,
			String outcome,
			String correlationId,
			String metadata,
			UUID requestId,
			UUID agentRunId,
			UUID agentDefinitionId,
			Integer configVersion,
			UUID resourceIdentityPrincipalId,
			UUID membershipRoleId,
			UUID rolePermissionId,
			UUID documentId,
			UUID chunkId,
			UUID documentRoleGrantId,
			UUID documentUserGrantId,
			UUID toolDefinitionId,
			Integer policyVersion,
			UUID approvalId,
			UUID executionId,
			Integer executionAttemptNumber,
			Instant occurredAt) {
		return new AuditEvent(
				organization, actor, null, eventType, outcome, correlationId, metadata,
				requestId, agentRunId, agentDefinitionId, configVersion,
				resourceIdentityPrincipalId, membershipRoleId, rolePermissionId, documentId, chunkId,
				documentRoleGrantId, documentUserGrantId, toolDefinitionId, policyVersion, approvalId,
				executionId, executionAttemptNumber, occurredAt);
	}

	public static AuditEvent forPlatformService(
			String serviceKey,
			String eventType,
			String outcome,
			String correlationId,
			String metadata,
			UUID resourceIdentityPrincipalId,
			Instant occurredAt) {
		AuditEvent event = new AuditEvent(
				null, null, serviceKey, eventType, outcome, correlationId, metadata,
				null, null, null, null, resourceIdentityPrincipalId,
				null, null, null, null, null, null, null, null, null, null, null, occurredAt);
		return event;
	}

	public static AuditEvent forPlatformIdentity(
			UUID actorIdentityPrincipalId,
			String eventType,
			String outcome,
			String correlationId,
			String metadata,
			UUID resourceIdentityPrincipalId,
			Instant occurredAt) {
		return new AuditEvent(
				actorIdentityPrincipalId,
				eventType,
				outcome,
				correlationId,
				metadata,
				resourceIdentityPrincipalId,
				occurredAt);
	}

	public UUID getAuditEventId() { return auditEventId; }
	public String getScopeKind() { return scopeKind; }
	public String getActorKind() { return actorKind; }
	public UUID getActorMembershipId() {
		return actorMembership == null ? null : actorMembership.getMembershipId();
	}
	public UUID getActorIdentityPrincipalId() { return actorIdentityPrincipalId; }
	public String getActorServiceKey() { return actorServiceKey; }
	public String getEventType() { return eventType; }
	public String getOutcome() { return outcome; }
	public String getCorrelationId() { return correlationId; }
	public Instant getOccurredAt() { return occurredAt; }
	public String getMetadata() { return metadata; }
	public UUID getRequestId() { return requestId; }
	public UUID getAgentRunId() { return agentRunId; }
	public UUID getAgentDefinitionId() { return agentDefinitionId; }
	public Integer getConfigVersion() { return configVersion; }
	public UUID getResourceIdentityPrincipalId() { return resourceIdentityPrincipalId; }
	public UUID getMembershipRoleId() { return membershipRoleId; }
	public UUID getRolePermissionId() { return rolePermissionId; }
	public UUID getDocumentId() { return documentId; }
	public UUID getChunkId() { return chunkId; }
	public UUID getDocumentRoleGrantId() { return documentRoleGrantId; }
	public UUID getDocumentUserGrantId() { return documentUserGrantId; }
	public UUID getToolDefinitionId() { return toolDefinitionId; }
	public Integer getPolicyVersion() { return policyVersion; }
	public UUID getApprovalId() { return approvalId; }
	public UUID getExecutionId() { return executionId; }
	public Integer getExecutionAttemptNumber() { return executionAttemptNumber; }

	@PreUpdate
	private void rejectUpdate() {
		throw new IllegalStateException("Audit events are append-only and cannot be updated.");
	}

	@PreRemove
	private void rejectHardDelete() {
		throw new IllegalStateException("Audit events are append-only and cannot be hard-deleted.");
	}

	private static String requireText(String value, int maximumLength, String label) {
		Objects.requireNonNull(value, label + " is required.");
		if (value.isBlank() || value.length() > maximumLength) {
			throw new IllegalArgumentException(label + " is invalid.");
		}
		return value;
	}
}
