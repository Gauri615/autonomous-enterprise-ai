package com.autonomousenterprise.api.support.api;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateRequestMessageRequest(
		@NotBlank @Size(max = 32) String messageKind,
		@NotBlank @Size(max = 12000) String body) {

	@JsonAnySetter
	public void rejectUnknownProperty(String name, Object value) {
		throw new IllegalArgumentException("Unknown request property.");
	}
}
