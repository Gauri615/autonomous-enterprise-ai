package com.autonomousenterprise.api.tool.api;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.annotation.JsonAnySetter;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import java.util.UUID;

public record CreateApprovalRequest(
		@NotBlank @Pattern(regexp = "simulate\\.support-diagnostic") String toolKey,
		@NotBlank @Pattern(regexp = "1") String toolVersion,
		@NotNull JsonNode arguments,
		UUID agentRunId) {

	@JsonAnySetter
	public void rejectUnknownField(String field, Object value) {
		throw new IllegalArgumentException("Unsupported approval request field.");
	}
}
