package com.autonomousenterprise.api.security;

import com.autonomousenterprise.api.persistence.identity.OidcIssuer;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.client.registration.ClientRegistrations;
import org.springframework.security.oauth2.client.registration.InMemoryClientRegistrationRepository;

@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(prefix = "enterprise.security.oidc", name = "enabled", havingValue = "true")
public class OidcClientConfiguration {

	public static final String REGISTRATION_ID = "enterprise-oidc";
	public static final String AUTHORIZATION_PATH = "/oauth2/authorization/" + REGISTRATION_ID;
	public static final String CALLBACK_PATH = "/login/oauth2/code/" + REGISTRATION_ID;

	@Bean
	ClientRegistrationRepository clientRegistrationRepository(OidcClientProperties properties) {
		requireConfigured(properties.getIssuerUri(), "OIDC_ISSUER_URI");
		requireConfigured(properties.getClientId(), "OIDC_CLIENT_ID");
		requireConfigured(properties.getClientSecret(), "OIDC_CLIENT_SECRET");

		String issuer = new OidcIssuer(properties.getIssuerUri()).value();
		ClientRegistration registration = ClientRegistrations.fromIssuerLocation(issuer)
				.registrationId(REGISTRATION_ID)
				.clientId(properties.getClientId())
				.clientSecret(properties.getClientSecret())
				.scope("openid")
				.clientName("Enterprise OIDC")
				.build();
		return new InMemoryClientRegistrationRepository(registration);
	}

	private static void requireConfigured(String value, String variableName) {
		if (value == null || value.isBlank()) {
			throw new IllegalStateException(variableName + " must be configured when OIDC is enabled.");
		}
	}
}
