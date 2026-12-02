package com.autonomousenterprise.api.persistence.knowledge;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import java.util.Arrays;

public enum KnowledgeDocumentStatus {
	DRAFT("draft"),
	ACTIVE("active"),
	ARCHIVED("archived");

	private final String apiValue;

	KnowledgeDocumentStatus(String apiValue) {
		this.apiValue = apiValue;
	}

	@JsonValue
	public String apiValue() {
		return apiValue;
	}

	@JsonCreator
	public static KnowledgeDocumentStatus fromApiValue(String value) {
		return Arrays.stream(values())
				.filter(status -> status.apiValue.equals(value))
				.findFirst()
				.orElseThrow(() -> new IllegalArgumentException("Unsupported knowledge document status."));
	}
}
