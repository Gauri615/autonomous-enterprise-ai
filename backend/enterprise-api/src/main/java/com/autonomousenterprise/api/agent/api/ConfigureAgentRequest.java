package com.autonomousenterprise.api.agent.api;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record ConfigureAgentRequest(
		@NotNull Boolean enabled,
		@Min(1) @Max(20) Integer maxRetrievalResults,
		Boolean allowTroubleshooting) {
}
