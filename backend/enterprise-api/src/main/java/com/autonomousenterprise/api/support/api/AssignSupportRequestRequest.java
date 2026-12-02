package com.autonomousenterprise.api.support.api;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.UUID;

public record AssignSupportRequestRequest(
		@JsonProperty(value = "assignedToMembershipId", required = true) UUID assignedToMembershipId) {

	@JsonAnySetter
	public void rejectUnknownProperty(String name, Object value) {
		throw new IllegalArgumentException("Unknown request property.");
	}
}
