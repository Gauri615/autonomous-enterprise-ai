package com.autonomousenterprise.api.persistence.audit;

import java.util.UUID;

public record AuditEventResource(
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

	public static AuditEventResource none() {
		return new AuditEventResource(
				null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null);
	}

	public static AuditEventResource request(UUID requestId) {
		return new AuditEventResource(
				requestId, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null);
	}

	public static AuditEventResource document(UUID requestId, UUID documentId) {
		return new AuditEventResource(
				requestId, null, null, null, null, null, null, documentId, null, null, null, null, null, null, null, null);
	}

	public static AuditEventResource documentUserGrant(UUID documentId, UUID grantId) {
		return new AuditEventResource(
				null, null, null, null, null, null, null, documentId, null, null, grantId, null, null, null, null, null);
	}

	public static AuditEventResource documentRoleGrant(UUID documentId, UUID grantId) {
		return new AuditEventResource(
				null, null, null, null, null, null, null, documentId, null, grantId, null, null, null, null, null, null);
	}

	public static AuditEventResource toolPolicy(UUID toolDefinitionId, int policyVersion) {
		return new AuditEventResource(
				null, null, null, null, null, null, null, null, null, null, null,
				toolDefinitionId, policyVersion, null, null, null);
	}

	public static AuditEventResource approval(
			UUID requestId,
			UUID agentRunId,
			UUID agentDefinitionId,
			Integer configVersion,
			UUID toolDefinitionId,
			int policyVersion,
			UUID approvalId) {
		return new AuditEventResource(
				requestId, agentRunId, agentDefinitionId, configVersion, null, null, null, null, null, null, null,
				toolDefinitionId, policyVersion, approvalId, null, null);
	}

	public static AuditEventResource execution(
			UUID requestId,
			UUID toolDefinitionId,
			int policyVersion,
			UUID approvalId,
			UUID executionId,
			Integer attemptNumber) {
		return new AuditEventResource(
				requestId, null, null, null, null, null, null, null, null, null, null,
				toolDefinitionId, policyVersion, approvalId, executionId, attemptNumber);
	}
}
