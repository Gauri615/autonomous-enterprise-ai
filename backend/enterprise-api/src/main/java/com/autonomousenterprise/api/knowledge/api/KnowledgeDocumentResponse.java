package com.autonomousenterprise.api.knowledge.api;

import com.autonomousenterprise.api.persistence.knowledge.KnowledgeAccessMode;
import com.autonomousenterprise.api.persistence.knowledge.KnowledgeDocumentStatus;
import java.time.Instant;
import java.util.UUID;

public record KnowledgeDocumentResponse(
		UUID documentId,
		String documentKey,
		int revision,
		String title,
		String sourceReference,
		KnowledgeAccessMode accessMode,
		KnowledgeDocumentStatus status,
		UUID curatedByMembershipId,
		Instant createdAt,
		Instant updatedAt,
		long rowVersion) {
}
