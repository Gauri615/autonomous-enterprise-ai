package com.autonomousenterprise.api.identity.api;

import java.time.Instant;
import java.util.UUID;

public record OrganizationMembershipDirectoryEntry(
		UUID membershipId,
		String status,
		Instant activatedAt) {
}
