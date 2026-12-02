package com.autonomousenterprise.api.security;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2Error;

class OidcLoginFailureHandlerTests {

	@Test
	void providerOutageReturnsGenericUnavailableError() throws Exception {
		var handler = new OidcLoginFailureHandler(new ApiSecurityErrorHandler());
		var request = new MockHttpServletRequest("GET", "/login/oauth2/code/enterprise-oidc");
		var response = new MockHttpServletResponse();
		var exception = new OAuth2AuthenticationException(
				new OAuth2Error("temporarily_unavailable"),
				"provider details must not be exposed");

		handler.onAuthenticationFailure(request, response, exception);

		assertThat(response.getStatus()).isEqualTo(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
		assertThat(response.getContentAsString())
				.contains("\"errorCode\":\"AUTHENTICATION_UNAVAILABLE\"")
				.contains("\"message\":\"Authentication is temporarily unavailable.\"")
				.doesNotContain("provider details");
	}
}
