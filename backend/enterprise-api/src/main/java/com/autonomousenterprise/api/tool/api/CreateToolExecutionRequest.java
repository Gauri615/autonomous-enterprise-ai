package com.autonomousenterprise.api.tool.api;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

public record CreateToolExecutionRequest(@NotNull UUID approvalId) {

	@JsonAnySetter
	public void rejectUnknownField(String field, Object value) {
		throw new IllegalArgumentException("Unsupported tool-execution request field.");
	}
}
