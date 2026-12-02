package com.autonomousenterprise.api.persistence.support;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import java.util.Arrays;

public enum RequestMessageKind {
	CLARIFICATION("clarification"),
	RESPONSE("response"),
	INTERNAL_NOTE("internal_note");

	private final String apiValue;

	RequestMessageKind(String apiValue) {
		this.apiValue = apiValue;
	}

	@JsonValue
	public String apiValue() {
		return apiValue;
	}

	@JsonCreator
	public static RequestMessageKind fromApiValue(String value) {
		return Arrays.stream(values())
				.filter(kind -> kind.apiValue.equals(value))
				.findFirst()
				.orElseThrow(() -> new IllegalArgumentException("Unsupported request message kind."));
	}
}
