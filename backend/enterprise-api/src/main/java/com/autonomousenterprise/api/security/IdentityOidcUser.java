package com.autonomousenterprise.api.security;

import java.util.Collection;
import java.util.Map;
import java.util.UUID;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.oauth2.core.oidc.OidcUserInfo;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;

public final class IdentityOidcUser implements OidcUser {

	private final OidcUser delegate;
	private final UUID identityPrincipalId;

	public IdentityOidcUser(OidcUser delegate, UUID identityPrincipalId) {
		this.delegate = delegate;
		this.identityPrincipalId = identityPrincipalId;
	}

	public UUID getIdentityPrincipalId() {
		return identityPrincipalId;
	}

	@Override
	public Map<String, Object> getClaims() {
		return delegate.getClaims();
	}

	@Override
	public OidcUserInfo getUserInfo() {
		return delegate.getUserInfo();
	}

	@Override
	public OidcIdToken getIdToken() {
		return delegate.getIdToken();
	}

	@Override
	public Collection<? extends GrantedAuthority> getAuthorities() {
		return delegate.getAuthorities();
	}

	@Override
	public Map<String, Object> getAttributes() {
		return delegate.getAttributes();
	}

	@Override
	public String getName() {
		return identityPrincipalId.toString();
	}
}
