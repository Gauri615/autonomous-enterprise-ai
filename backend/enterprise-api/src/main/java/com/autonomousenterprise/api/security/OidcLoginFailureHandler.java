package com.autonomousenterprise.api.security;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;
import org.springframework.stereotype.Component;

@Component
public class OidcLoginFailureHandler implements AuthenticationFailureHandler {

	private final ApiSecurityErrorHandler apiSecurityErrorHandler;

	public OidcLoginFailureHandler(ApiSecurityErrorHandler apiSecurityErrorHandler) {
		this.apiSecurityErrorHandler = apiSecurityErrorHandler;
	}

	@Override
	public void onAuthenticationFailure(
			HttpServletRequest request,
			HttpServletResponse response,
			AuthenticationException exception) throws IOException, ServletException {
		if (exception instanceof OAuth2AuthenticationException oauth2Exception
				&& ("temporarily_unavailable".equals(oauth2Exception.getError().getErrorCode())
						|| "server_error".equals(oauth2Exception.getError().getErrorCode()))) {
			apiSecurityErrorHandler.authenticationUnavailable(request, response);
			return;
		}
		response.setHeader("Cache-Control", "no-store");
		response.sendRedirect(request.getContextPath() + "/api/v1/auth/login-failed");
	}
}
