package com.autonomousenterprise.api.tool.api;

import java.time.Instant;
import java.util.UUID;

public record ToolPolicyResponse(
		String toolKey,
		String toolVersion,
		UUID toolDefinitionId,
		int policyVersion,
		boolean enabled,
		boolean approvalRequired,
		Instant createdAt) {
}
