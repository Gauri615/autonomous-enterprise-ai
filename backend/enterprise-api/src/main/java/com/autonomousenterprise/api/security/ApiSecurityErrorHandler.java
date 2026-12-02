package com.autonomousenterprise.api.security;

import com.autonomousenterprise.api.correlation.CorrelationIdFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.Instant;
import org.slf4j.MDC;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.stereotype.Component;

@Component
public class ApiSecurityErrorHandler implements AuthenticationEntryPoint, AccessDeniedHandler {

	@Override
	public void commence(
			HttpServletRequest request,
			HttpServletResponse response,
			org.springframework.security.core.AuthenticationException exception) throws IOException {
		writeError(request, response, HttpServletResponse.SC_UNAUTHORIZED,
				"UNAUTHENTICATED", "Authentication is required.");
	}

	@Override
	public void handle(
			HttpServletRequest request,
			HttpServletResponse response,
			AccessDeniedException exception) throws IOException {
		writeError(request, response, HttpServletResponse.SC_FORBIDDEN,
				"ACCESS_DENIED", "The request is not permitted.");
	}

	public void authenticationUnavailable(HttpServletRequest request, HttpServletResponse response)
			throws IOException {
		writeError(request, response, HttpServletResponse.SC_SERVICE_UNAVAILABLE,
				"AUTHENTICATION_UNAVAILABLE", "Authentication is temporarily unavailable.");
	}

	public void organizationContextRequired(HttpServletRequest request, HttpServletResponse response)
			throws IOException {
		writeError(request, response, HttpServletResponse.SC_CONFLICT,
				"ORGANIZATION_CONTEXT_REQUIRED",
				"Select an active organization membership before accessing organization resources.");
	}

	public void organizationAccessDenied(HttpServletRequest request, HttpServletResponse response)
			throws IOException {
		writeError(request, response, HttpServletResponse.SC_FORBIDDEN,
				"ORGANIZATION_ACCESS_DENIED", "The request is not permitted for this organization.");
	}

	public void authorizationUnavailable(HttpServletRequest request, HttpServletResponse response)
			throws IOException {
		writeError(request, response, HttpServletResponse.SC_SERVICE_UNAVAILABLE,
				"AUTHORIZATION_UNAVAILABLE", "Organization authorization is temporarily unavailable.");
	}

	private void writeError(
			HttpServletRequest request, HttpServletResponse response, int status, String code, String message)
			throws IOException {
		String correlationId = MDC.get(CorrelationIdFilter.MDC_KEY);
		response.setStatus(status);
		response.setCharacterEncoding("UTF-8");
		response.setContentType("application/json");
		response.setHeader("Cache-Control", "no-store");
		response.getWriter().write("{"
				+ "\"timestamp\":" + quote(Instant.now().toString()) + ","
				+ "\"status\":" + status + ","
				+ "\"errorCode\":" + quote(code) + ","
				+ "\"message\":" + quote(message) + ","
				+ "\"path\":" + quote(request.getRequestURI()) + ","
				+ "\"correlationId\":" + nullableQuote(correlationId) + ","
				+ "\"fieldErrors\":[]}");
	}

	private static String nullableQuote(String value) {
		return value == null ? "null" : quote(value);
	}

	private static String quote(String value) {
		StringBuilder escaped = new StringBuilder(value.length() + 2).append('"');
		for (int index = 0; index < value.length(); index++) {
			char character = value.charAt(index);
			switch (character) {
				case '"' -> escaped.append("\\\"");
				case '\\' -> escaped.append("\\\\");
				case '\b' -> escaped.append("\\b");
				case '\f' -> escaped.append("\\f");
				case '\n' -> escaped.append("\\n");
				case '\r' -> escaped.append("\\r");
				case '\t' -> escaped.append("\\t");
				default -> {
					if (character < 0x20) {
						escaped.append(String.format("\\u%04x", (int) character));
					}
					else {
						escaped.append(character);
					}
				}
			}
		}
		return escaped.append('"').toString();
	}
}
