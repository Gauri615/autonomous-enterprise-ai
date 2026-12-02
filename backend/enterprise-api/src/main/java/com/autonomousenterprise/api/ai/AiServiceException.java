package com.autonomousenterprise.api.ai;

import org.springframework.http.HttpStatus;

public class AiServiceException extends RuntimeException {

	private final HttpStatus status;
	private final String errorCode;
	private final String safeMessage;

	public AiServiceException(HttpStatus status, String errorCode, String safeMessage) {
		super(safeMessage);
		this.status = status;
		this.errorCode = errorCode;
		this.safeMessage = safeMessage;
	}

	public HttpStatus status() {
		return status;
	}

	public String errorCode() {
		return errorCode;
	}

	public String safeMessage() {
		return safeMessage;
	}
}
