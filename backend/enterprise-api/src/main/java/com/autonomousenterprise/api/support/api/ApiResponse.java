package com.autonomousenterprise.api.support.api;

import com.fasterxml.jackson.annotation.JsonInclude;

public record ApiResponse<T>(T data, Meta meta) {

	public static <T> ApiResponse<T> resource(T data, String correlationId) {
		return new ApiResponse<>(data, new Meta(correlationId, null));
	}

	public static <T> ApiResponse<T> page(T data, String correlationId, int limit, String nextCursor) {
		return new ApiResponse<>(data, new Meta(correlationId, new Page(limit, nextCursor)));
	}

	@JsonInclude(JsonInclude.Include.NON_NULL)
	public record Meta(String correlationId, Page page) {
	}

	public record Page(int limit, String nextCursor) {
	}
}
