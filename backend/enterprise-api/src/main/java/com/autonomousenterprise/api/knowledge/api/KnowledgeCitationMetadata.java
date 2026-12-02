package com.autonomousenterprise.api.knowledge.api;

import java.util.UUID;

public record KnowledgeCitationMetadata(
		UUID documentId,
		UUID chunkId,
		String documentKey,
		int revision,
		String title,
		String sourceReference,
		int chunkNumber) {
}
