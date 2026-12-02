package com.autonomousenterprise.api.knowledge.api;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record KnowledgeRetrievalRequest(
		@NotBlank @Size(max = 1000) String query,
		@Min(1) @Max(20) int limit) {

	@JsonAnySetter
	public void rejectUnknownProperty(String name, Object value) {
		throw new IllegalArgumentException("Unknown knowledge retrieval property.");
	}
}
