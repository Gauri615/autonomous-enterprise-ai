package com.autonomousenterprise.api.support.api;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record UpdateSupportRequestRequest(
		@NotBlank @Size(max = 32) String outcomeStatus,
		@Size(max = 1000) String reason) {

	@JsonAnySetter
	public void rejectUnknownProperty(String name, Object value) {
		throw new IllegalArgumentException("Unknown request property.");
	}
}
