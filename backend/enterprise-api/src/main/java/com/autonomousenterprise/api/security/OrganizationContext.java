package com.autonomousenterprise.api.security;

import java.util.Objects;
import java.util.UUID;

public record OrganizationContext(
		UUID identityPrincipalId, UUID organizationId, UUID membershipId, String organizationName) {

	public OrganizationContext {
		Objects.requireNonNull(identityPrincipalId, "Identity principal ID is required.");
		Objects.requireNonNull(organizationId, "Organization ID is required.");
		Objects.requireNonNull(membershipId, "Membership ID is required.");
		Objects.requireNonNull(organizationName, "Organization name is required.");
	}
}
