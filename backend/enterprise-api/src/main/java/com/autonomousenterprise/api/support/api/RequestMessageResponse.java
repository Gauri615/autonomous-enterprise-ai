package com.autonomousenterprise.api.support.api;

import com.autonomousenterprise.api.persistence.support.RequestMessageAuthorKind;
import com.autonomousenterprise.api.persistence.support.RequestMessageKind;
import java.time.Instant;
import java.util.UUID;

public record RequestMessageResponse(
		UUID messageId,
		UUID requestId,
		UUID authorMembershipId,
		RequestMessageAuthorKind authorKind,
		RequestMessageKind messageKind,
		String body,
		Instant createdAt) {
}
