package com.autonomousenterprise.api.util;

import jakarta.servlet.http.HttpServletRequest;

/**
 * Shared utility for determining whether an incoming HTTP request targets the {@code /api} path
 * hierarchy. Filters that scope their behaviour to API endpoints use this to avoid duplicating the
 * same path-matching logic.
 */
public final class ApiPathMatcher {

	private static final String API_PATH = "/api";

	private ApiPathMatcher() {
	}

	/**
	 * Returns {@code true} when the request's decoded path (after stripping the servlet context
	 * path) is exactly {@code /api} or starts with {@code /api/}.
	 */
	public static boolean isApiRequest(HttpServletRequest request) {
		String contextPath = request.getContextPath();
		String requestPath = request.getRequestURI().substring(contextPath.length());
		return requestPath.equals(API_PATH) || requestPath.startsWith(API_PATH + "/");
	}
}
