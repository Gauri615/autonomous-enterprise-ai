package com.autonomousenterprise.api.security;

public class OidcIdentityRejectedException extends RuntimeException {

	public OidcIdentityRejectedException() {
		super("The authenticated identity is not eligible.");
	}
}
