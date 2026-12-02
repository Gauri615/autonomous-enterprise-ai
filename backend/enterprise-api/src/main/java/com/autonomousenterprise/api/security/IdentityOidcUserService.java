package com.autonomousenterprise.api.security;

import com.autonomousenterprise.api.persistence.identity.ExternalSubject;
import com.autonomousenterprise.api.persistence.identity.OidcIssuer;
import java.util.Objects;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataAccessException;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserRequest;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserService;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserService;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.stereotype.Service;

@Service
public class IdentityOidcUserService implements OAuth2UserService<OidcUserRequest, OidcUser> {

	private final OAuth2UserService<OidcUserRequest, OidcUser> oidcUserService;
	private final OidcIdentityService oidcIdentityService;

	@Autowired
	public IdentityOidcUserService(OidcIdentityService oidcIdentityService) {
		this(oidcIdentityService, new OidcUserService());
	}

	IdentityOidcUserService(
			OidcIdentityService oidcIdentityService,
			OAuth2UserService<OidcUserRequest, OidcUser> oidcUserService) {
		this.oidcUserService = Objects.requireNonNull(oidcUserService);
		this.oidcIdentityService = Objects.requireNonNull(oidcIdentityService);
	}

	@Override
	public OidcUser loadUser(OidcUserRequest userRequest) throws OAuth2AuthenticationException {
		OidcUser oidcUser = oidcUserService.loadUser(userRequest);
		String issuerValue = oidcUser.getClaimAsString("iss");
		String subjectValue = oidcUser.getSubject();
		if (issuerValue == null || subjectValue == null) {
			throw authenticationRejected();
		}

		try {
			var issuer = new OidcIssuer(issuerValue);
			var subject = new ExternalSubject(subjectValue);
			return new IdentityOidcUser(
					oidcUser, oidcIdentityService.resolveOrProvision(issuer, subject));
		}
		catch (OidcIdentityRejectedException | IllegalArgumentException exception) {
			throw authenticationRejected();
		}
		catch (DataAccessException exception) {
			throw new OAuth2AuthenticationException(
					new OAuth2Error("temporarily_unavailable"),
					"Authentication could not be completed.");
		}
	}

	private OAuth2AuthenticationException authenticationRejected() {
		return new OAuth2AuthenticationException(
				new OAuth2Error("access_denied"), "Authentication could not be completed.");
	}
}
