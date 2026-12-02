package com.autonomousenterprise.api.knowledge.api;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

public record KnowledgeAccessGrantRequest(@NotNull UUID targetId) {

	@JsonAnySetter
	public void rejectUnknownProperty(String name, Object value) {
		throw new IllegalArgumentException("Unknown knowledge grant property.");
	}
}
