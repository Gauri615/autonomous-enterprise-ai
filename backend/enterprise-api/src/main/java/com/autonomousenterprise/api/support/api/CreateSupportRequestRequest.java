package com.autonomousenterprise.api.support.api;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateSupportRequestRequest(
		@NotBlank @Size(max = 255) String title,
		@NotBlank @Size(max = 12000) String description) {

	@JsonAnySetter
	public void rejectUnknownProperty(String name, Object value) {
		throw new IllegalArgumentException("Unknown request property.");
	}
}
