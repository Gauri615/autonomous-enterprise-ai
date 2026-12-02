package com.autonomousenterprise.api.support.api;

import com.autonomousenterprise.api.persistence.support.SupportRequestStatus;
import java.time.Instant;
import java.util.UUID;

public record SupportRequestSummary(
		UUID requestId,
		UUID requesterMembershipId,
		UUID assignedToMembershipId,
		String title,
		SupportRequestStatus status,
		Instant createdAt,
		Instant updatedAt) {
}
