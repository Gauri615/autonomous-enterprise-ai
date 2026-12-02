package com.autonomousenterprise.api.tool.api;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonAnySetter;
import jakarta.validation.constraints.NotNull;

public record ApprovalDecisionRequest(@NotNull Decision decision) {

	public enum Decision {
		@JsonProperty("approve")
		APPROVE,
		@JsonProperty("reject")
		REJECT
	}

	@JsonAnySetter
	public void rejectUnknownField(String field, Object value) {
		throw new IllegalArgumentException("Unsupported approval decision field.");
	}
}
