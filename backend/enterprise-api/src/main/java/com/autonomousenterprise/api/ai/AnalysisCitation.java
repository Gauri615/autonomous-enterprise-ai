package com.autonomousenterprise.api.ai;

import java.util.UUID;

public record AnalysisCitation(
		UUID documentId,
		UUID chunkId,
		String documentKey,
		int revision,
		String title,
		String sourceReference,
		int chunkNumber) {
}
