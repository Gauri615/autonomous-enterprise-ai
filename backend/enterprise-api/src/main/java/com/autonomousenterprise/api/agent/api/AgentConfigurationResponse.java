package com.autonomousenterprise.api.agent.api;

import java.time.Instant;
import java.util.UUID;

public record AgentConfigurationResponse(
		UUID agentDefinitionId,
		String agentKey,
		String definitionVersion,
		int configVersion,
		boolean enabled,
		int maxRetrievalResults,
		boolean allowTroubleshooting,
		Instant createdAt) {
}
