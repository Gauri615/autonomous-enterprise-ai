package com.autonomousenterprise.api.tool.api;

import java.util.UUID;

public record ToolExecutionHistoryResponse(
		ToolExecutionResponse execution,
		UUID agentRunId,
		UUID agentDefinitionId,
		Integer configVersion,
		String toolKey,
		String toolVersion,
		int policyVersion,
		UUID executedByMembershipId,
		String correlationId) {
}
