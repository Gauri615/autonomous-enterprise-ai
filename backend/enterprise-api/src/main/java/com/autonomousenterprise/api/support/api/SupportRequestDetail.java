package com.autonomousenterprise.api.support.api;

import com.autonomousenterprise.api.persistence.support.SupportRequestStatus;
import java.time.Instant;
import java.util.UUID;

public record SupportRequestDetail(
		UUID requestId,
		UUID requesterMembershipId,
		UUID assignedToMembershipId,
		String title,
		String description,
		SupportRequestStatus status,
		Instant createdAt,
		Instant updatedAt,
		Instant resolvedAt,
		long rowVersion) {
}
