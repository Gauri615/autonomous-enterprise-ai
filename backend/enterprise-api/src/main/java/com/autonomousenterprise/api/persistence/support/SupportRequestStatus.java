package com.autonomousenterprise.api.persistence.support;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import java.util.Arrays;

public enum SupportRequestStatus {
	OPEN("open"),
	IN_PROGRESS("in_progress"),
	ANSWERED("answered"),
	ESCALATED("escalated"),
	AWAITING_APPROVAL("awaiting_approval"),
	REJECTED("rejected"),
	FAILED("failed"),
	CLOSED("closed");

	private final String apiValue;

	SupportRequestStatus(String apiValue) {
		this.apiValue = apiValue;
	}

	@JsonValue
	public String apiValue() {
		return apiValue;
	}

	@JsonCreator
	public static SupportRequestStatus fromApiValue(String value) {
		return Arrays.stream(values())
				.filter(status -> status.apiValue.equals(value))
				.findFirst()
				.orElseThrow(() -> new IllegalArgumentException("Unsupported support request status."));
	}

	public boolean canTransitionTo(SupportRequestStatus target) {
		return switch (this) {
			case OPEN -> target == IN_PROGRESS || target == ESCALATED || target == FAILED || target == CLOSED;
			case IN_PROGRESS -> target == ANSWERED || target == ESCALATED
					|| target == AWAITING_APPROVAL || target == REJECTED || target == FAILED || target == CLOSED;
			case AWAITING_APPROVAL -> target == IN_PROGRESS || target == ESCALATED
					|| target == REJECTED || target == FAILED || target == CLOSED;
			case ESCALATED -> target == IN_PROGRESS || target == FAILED || target == CLOSED;
			case ANSWERED, REJECTED -> target == CLOSED;
			case FAILED -> target == IN_PROGRESS || target == CLOSED;
			case CLOSED -> false;
		};
	}

	public boolean isResolved() {
		return this == ANSWERED || this == REJECTED || this == FAILED || this == CLOSED;
	}
}
