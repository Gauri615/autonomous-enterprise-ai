package com.autonomousenterprise.api.knowledge.api;

import com.autonomousenterprise.api.persistence.identity.GrantStatus;
import java.time.Instant;
import java.util.UUID;

public record KnowledgeGrantResponse(
		UUID grantId,
		UUID targetId,
		GrantStatus status,
		Instant grantedAt,
		UUID grantedByMembershipId,
		Instant revokedAt,
		UUID revokedByMembershipId) {
}
