package com.autonomousenterprise.api.knowledge.api;

import java.util.UUID;

public record KnowledgeChunkResponse(UUID chunkId, int chunkNumber, String content) {
}
