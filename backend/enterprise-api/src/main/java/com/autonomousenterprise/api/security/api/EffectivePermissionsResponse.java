package com.autonomousenterprise.api.security.api;

import java.util.List;
import java.util.UUID;

public record EffectivePermissionsResponse(
		UUID organizationId,
		UUID membershipId,
		List<String> permissions) {
}
