package com.autonomousenterprise.api.knowledge.api;

import com.autonomousenterprise.api.persistence.identity.GrantStatus;
import java.time.Instant;
import java.util.UUID;

public record KnowledgeGrantSummaryResponse(
		String grantType,
		UUID grantId,
		UUID targetId,
		String targetStatus,
		GrantStatus status,
		Instant grantedAt,
		UUID grantedByMembershipId,
		Instant revokedAt,
		UUID revokedByMembershipId) {
}
