package com.autonomousenterprise.api.knowledge.api;

import java.util.UUID;

public record KnowledgeRetrievalResult(
		UUID documentId,
		UUID chunkId,
		String documentKey,
		int revision,
		String title,
		String sourceReference,
		int chunkNumber,
		String content) {
}
