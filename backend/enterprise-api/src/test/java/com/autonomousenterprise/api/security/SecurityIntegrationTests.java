package com.autonomousenterprise.api.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.oidcLogin;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.autonomousenterprise.api.correlation.CorrelationIdFilter;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class SecurityIntegrationTests {

	private static final UUID PRINCIPAL_ID =
			UUID.fromString("00112233-4455-6677-8899-aabbccddeeff");

	@Autowired
	private MockMvc mockMvc;

	@Test
	void publicMetadataAndHealthRemainAccessible() throws Exception {
		mockMvc.perform(get("/api/v1/meta"))
				.andExpect(status().isOk())
				.andExpect(header().exists(CorrelationIdFilter.HEADER_NAME))
				.andExpect(header().string("X-Content-Type-Options", "nosniff"));
		mockMvc.perform(get("/actuator/health"))
				.andExpect(status().isOk());
	}

	@Test
	void unauthenticatedProtectedRequestUsesSafeApiErrorResponse() throws Exception {
		mockMvc.perform(get("/api/v1/auth/session")
						.header(CorrelationIdFilter.HEADER_NAME, "auth-test-123"))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.errorCode").value("UNAUTHENTICATED"))
				.andExpect(jsonPath("$.message").value("Authentication is required."))
				.andExpect(jsonPath("$.correlationId").value("auth-test-123"))
				.andExpect(header().string("X-Frame-Options", "DENY"))
				.andExpect(header().string("Cache-Control", "no-store"));
	}

	@Test
	void authenticatedOidcIdentityCanReadItsSessionWithoutSelectingAnOrganization() throws Exception {
		mockMvc.perform(get("/api/v1/auth/session")
						.param("organizationId", UUID.randomUUID().toString())
						.header("X-Organization-ID", UUID.randomUUID().toString())
						.with(oidcLogin().oidcUser(authenticatedUser())))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.identityPrincipalId").value(PRINCIPAL_ID.toString()))
				.andExpect(jsonPath("$.organizationId").doesNotExist());
	}

	@Test
	void csrfIsRequiredForLogoutAndSuccessfulLogoutInvalidatesAuthentication() throws Exception {
		mockMvc.perform(post("/api/v1/auth/logout")
						.with(oidcLogin().oidcUser(authenticatedUser())))
				.andExpect(status().isForbidden())
				.andExpect(jsonPath("$.errorCode").value("ACCESS_DENIED"));

		mockMvc.perform(post("/api/v1/auth/logout")
						.with(oidcLogin().oidcUser(authenticatedUser()))
						.with(csrf()))
				.andExpect(status().isNoContent());
	}

	@Test
	void csrfEndpointProvidesARequestTokenWithoutExposingSessionDetails() throws Exception {
		var result = mockMvc.perform(get("/api/v1/auth/csrf"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.headerName").value("X-CSRF-TOKEN"))
				.andExpect(jsonPath("$.token").isNotEmpty())
				.andExpect(header().string("Cache-Control", "no-store"))
				.andReturn();

		assertThat(result.getResponse().getContentAsString())
				.doesNotContain("accessToken", "refreshToken", "clientSecret");
	}

	@Test
	void csrfTokenFromPublicEndpointAuthorizesBrowserLogout() throws Exception {
		var csrfResponse = mockMvc.perform(get("/api/v1/auth/csrf"))
				.andExpect(status().isOk())
				.andReturn();
		Matcher tokenMatcher = Pattern.compile("\"token\":\"([^\"]+)\"")
				.matcher(csrfResponse.getResponse().getContentAsString());
		assertThat(tokenMatcher.find()).isTrue();
		MockHttpSession session = (MockHttpSession) csrfResponse.getRequest().getSession(false);
		assertThat(session).isNotNull();

		mockMvc.perform(post("/api/v1/auth/logout")
						.session(session)
						.header("X-CSRF-TOKEN", tokenMatcher.group(1))
						.with(oidcLogin().oidcUser(authenticatedUser())))
				.andExpect(status().isNoContent());
	}

	private static IdentityOidcUser authenticatedUser() {
		Instant issuedAt = Instant.now();
		Instant expiresAt = issuedAt.plusSeconds(300);
		var token = new OidcIdToken(
				"test-id-token",
				issuedAt,
				expiresAt,
				Map.of("iss", "https://id.example", "sub", "employee-123"));
		var delegate = new DefaultOidcUser(
				List.of(new SimpleGrantedAuthority("OIDC_USER")),
				token);
		return new IdentityOidcUser(delegate, PRINCIPAL_ID);
	}
}
