package com.autonomousenterprise.api.tool.api;

import com.fasterxml.jackson.databind.JsonNode;
import com.autonomousenterprise.api.persistence.tool.ApprovalRequest;
import com.autonomousenterprise.api.persistence.tool.ToolDefinition;
import com.autonomousenterprise.api.tool.ToolRegistry;
import java.time.Instant;
import java.util.Locale;
import java.util.UUID;

public record ApprovalResponse(
		UUID approvalId,
		UUID requestId,
		UUID agentRunId,
		UUID agentDefinitionId,
		Integer configVersion,
		String toolKey,
		String toolVersion,
		int policyVersion,
		String status,
		JsonNode proposedAction,
		UUID requestedByMembershipId,
		UUID decidedByMembershipId,
		Instant requestedAt,
		Instant decidedAt,
		Instant expiresAt) {

	public static ApprovalResponse from(
			ApprovalRequest approval, ToolDefinition definition, ToolRegistry registry) {
		ToolRegistry.ValidatedAction action = registry.validateStored(
				definition.getToolKey(), definition.getVersion(), approval.getProposedAction());
		JsonNode actionJson = registry.parseResult(action.canonicalArguments());
		return new ApprovalResponse(
				approval.getApprovalId(),
				approval.getRequestId(),
				approval.getAgentRunId(),
				approval.getAgentDefinitionId(),
				approval.getConfigVersion(),
				definition.getToolKey(),
				definition.getVersion(),
				approval.getPolicyVersion(),
				approval.getStatus().name().toLowerCase(Locale.ROOT),
				actionJson,
				approval.getRequestedByMembershipId(),
				approval.getDecidedByMembershipId(),
				approval.getRequestedAt(),
				approval.getDecidedAt(),
				approval.getExpiresAt());
	}
}
