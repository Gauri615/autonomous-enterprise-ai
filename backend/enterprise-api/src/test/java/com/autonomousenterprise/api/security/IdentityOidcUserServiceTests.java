package com.autonomousenterprise.api.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.autonomousenterprise.api.persistence.identity.ExternalIdentity;
import com.autonomousenterprise.api.persistence.identity.ExternalIdentityRepository;
import com.autonomousenterprise.api.persistence.identity.ExternalSubject;
import com.autonomousenterprise.api.persistence.identity.IdentityPrincipal;
import com.autonomousenterprise.api.persistence.identity.IdentityPrincipalRepository;
import com.autonomousenterprise.api.persistence.identity.IdentityPrincipalStatus;
import com.autonomousenterprise.api.persistence.identity.OidcIssuer;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserRequest;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.core.ClientAuthenticationMethod;
import org.springframework.security.oauth2.core.OAuth2AccessToken;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@ActiveProfiles("test")
@Sql(scripts = "/identity-schema-h2.sql")
@Transactional
class IdentityOidcUserServiceTests {

	private static final String ISSUER = "https://id.example/tenant";
	private static final String SUBJECT = "employee-123";

	@Autowired
	private OidcIdentityService oidcIdentityService;

	@Autowired
	private IdentityPrincipalRepository identityPrincipalRepository;

	@Autowired
	private ExternalIdentityRepository externalIdentityRepository;

	@Test
	void validatedOidcIssuerAndSubjectMapToGlobalPrincipal() {
		OidcUser mapped = identityOidcUserService(oidcIdentityService)
				.loadUser(userRequest());

		assertThat(mapped).isInstanceOf(IdentityOidcUser.class);
		assertThat(((IdentityOidcUser) mapped).getIdentityPrincipalId())
				.isEqualTo(oidcIdentityService.resolveOrProvision(
						new OidcIssuer(ISSUER), new ExternalSubject(SUBJECT)));
		assertThat(mapped.getName()).isEqualTo(
				((IdentityOidcUser) mapped).getIdentityPrincipalId().toString());
	}

	@Test
	void disabledPrincipalIsRejectedWithoutExposingIdentityDetails() {
		IdentityPrincipal principal = identityPrincipalRepository.saveAndFlush(new IdentityPrincipal());
		principal.transitionTo(IdentityPrincipalStatus.DISABLED, Instant.now());
		identityPrincipalRepository.saveAndFlush(principal);
		Instant verifiedAt = Instant.now();
		externalIdentityRepository.saveAndFlush(new ExternalIdentity(
				principal, new OidcIssuer(ISSUER), new ExternalSubject(SUBJECT), verifiedAt, verifiedAt));

		assertThatThrownBy(() -> identityOidcUserService(oidcIdentityService).loadUser(userRequest()))
				.isInstanceOf(org.springframework.security.oauth2.core.OAuth2AuthenticationException.class)
				.hasMessage("Authentication could not be completed.");
	}

	private static IdentityOidcUserService identityOidcUserService(OidcIdentityService identities) {
		return new IdentityOidcUserService(identities, request -> {
			OidcIdToken idToken = request.getIdToken();
			return new DefaultOidcUser(
					List.of(new SimpleGrantedAuthority("OIDC_USER")),
					idToken);
		});
	}

	private static OidcUserRequest userRequest() {
		Instant issuedAt = Instant.now();
		OidcIdToken idToken = new OidcIdToken(
				"test-id-token",
				issuedAt,
				issuedAt.plusSeconds(300),
				Map.of("iss", ISSUER, "sub", SUBJECT));
		OAuth2AccessToken accessToken = new OAuth2AccessToken(
				OAuth2AccessToken.TokenType.BEARER,
				"test-access-token",
				issuedAt,
				issuedAt.plusSeconds(300),
				Set.of("openid"));
		ClientRegistration registration = ClientRegistration.withRegistrationId("test")
				.clientId("test-client")
				.clientSecret("test-secret")
				.clientAuthenticationMethod(ClientAuthenticationMethod.CLIENT_SECRET_BASIC)
				.authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
				.redirectUri("https://api.example/login/oauth2/code/test")
				.authorizationUri("https://id.example/authorize")
				.tokenUri("https://id.example/token")
				.jwkSetUri("https://id.example/jwks")
				.userInfoUri("https://id.example/userinfo")
				.userNameAttributeName("sub")
				.issuerUri(ISSUER)
				.scope("openid")
				.clientName("test")
				.build();
		return new OidcUserRequest(registration, accessToken, idToken);
	}
}
