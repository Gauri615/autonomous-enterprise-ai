package com.autonomousenterprise.api.persistence.agent;

import com.fasterxml.jackson.annotation.JsonValue;

public enum AgentRunStatus {
	PENDING,
	RUNNING,
	COMPLETED,
	FAILED;

	@JsonValue
	public String apiValue() {
		return name().toLowerCase(java.util.Locale.ROOT);
	}
}
