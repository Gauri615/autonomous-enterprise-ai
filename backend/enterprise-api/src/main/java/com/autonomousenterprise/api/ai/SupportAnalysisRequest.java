package com.autonomousenterprise.api.ai;

import com.fasterxml.jackson.annotation.JsonAnySetter;

public record SupportAnalysisRequest(boolean includeTroubleshooting) {

	@JsonAnySetter
	public void rejectUnknownProperty(String name, Object value) {
		throw new IllegalArgumentException("Unknown analysis request property.");
	}
}
