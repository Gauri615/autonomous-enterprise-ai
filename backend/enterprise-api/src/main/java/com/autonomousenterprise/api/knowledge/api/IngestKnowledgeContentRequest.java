package com.autonomousenterprise.api.knowledge.api;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record IngestKnowledgeContentRequest(
		@NotBlank @Size(max = 400000) String content) {

	@JsonAnySetter
	public void rejectUnknownProperty(String name, Object value) {
		throw new IllegalArgumentException("Unknown knowledge ingestion property.");
	}
}
