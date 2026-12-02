package com.autonomousenterprise.api.persistence.support;

import com.fasterxml.jackson.annotation.JsonValue;

public enum RequestMessageAuthorKind {
	MEMBERSHIP,
	SYSTEM,
	AI;

	@JsonValue
	public String apiValue() {
		return name().toLowerCase(java.util.Locale.ROOT);
	}
}
