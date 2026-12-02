package com.autonomousenterprise.api.knowledge.api;

import com.autonomousenterprise.api.persistence.knowledge.KnowledgeAccessMode;
import com.fasterxml.jackson.annotation.JsonAnySetter;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CreateKnowledgeDocumentRequest(
		@NotBlank
		@Pattern(regexp = "[\\x21-\\x7e]{1,100}")
		String documentKey,
		@Min(1) int revision,
		@NotBlank @Size(max = 255) String title,
		@Size(max = 1000) @Pattern(regexp = "(?s).*\\S.*") String sourceReference,
		@NotNull KnowledgeAccessMode accessMode) {

	@JsonAnySetter
	public void rejectUnknownProperty(String name, Object value) {
		throw new IllegalArgumentException("Unknown knowledge document property.");
	}
}
