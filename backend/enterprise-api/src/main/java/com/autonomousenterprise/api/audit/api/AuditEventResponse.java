package com.autonomousenterprise.api.audit.api;

import com.autonomousenterprise.api.persistence.audit.AuditEvent;
import java.time.Instant;
import java.util.UUID;

public record AuditEventResponse(
		UUID auditEventId,
		String actorKind,
		UUID actorMembershipId,
		UUID actorIdentityPrincipalId,
		String actorServiceKey,
		String eventType,
		String outcome,
		String correlationId,
		Instant occurredAt,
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
		Integer executionAttemptNumber) {

	public static AuditEventResponse from(AuditEvent event) {
		return new AuditEventResponse(
				event.getAuditEventId(),
				event.getActorKind(),
				event.getActorMembershipId(),
				event.getActorIdentityPrincipalId(),
				event.getActorServiceKey(),
				event.getEventType(),
				event.getOutcome(),
				event.getCorrelationId(),
				event.getOccurredAt(),
				event.getMetadata(),
				event.getRequestId(),
				event.getAgentRunId(),
				event.getAgentDefinitionId(),
				event.getConfigVersion(),
				event.getResourceIdentityPrincipalId(),
				event.getMembershipRoleId(),
				event.getRolePermissionId(),
				event.getDocumentId(),
				event.getChunkId(),
				event.getDocumentRoleGrantId(),
				event.getDocumentUserGrantId(),
				event.getToolDefinitionId(),
				event.getPolicyVersion(),
				event.getApprovalId(),
				event.getExecutionId(),
				event.getExecutionAttemptNumber());
	}
}
