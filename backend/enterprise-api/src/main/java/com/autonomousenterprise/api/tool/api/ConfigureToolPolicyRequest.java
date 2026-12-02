package com.autonomousenterprise.api.tool.api;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import jakarta.validation.constraints.NotNull;

public record ConfigureToolPolicyRequest(@NotNull Boolean enabled) {

	@JsonAnySetter
	public void rejectUnknownField(String field, Object value) {
		throw new IllegalArgumentException("Unsupported tool policy request field.");
	}
}
