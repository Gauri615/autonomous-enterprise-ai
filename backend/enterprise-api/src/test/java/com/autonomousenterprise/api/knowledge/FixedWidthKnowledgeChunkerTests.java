package com.autonomousenterprise.api.knowledge;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import org.junit.jupiter.api.Test;

class FixedWidthKnowledgeChunkerTests {

	private final FixedWidthKnowledgeChunker chunker = new FixedWidthKnowledgeChunker();

	@Test
	void splitsAtCodePointBoundariesAndPreservesConfiguredOverlap() {
		String source = "a".repeat(1999) + "😀" + "b".repeat(201);

		List<String> chunks = chunker.split(source);

		assertThat(chunks).hasSize(2);
		assertThat(chunks.get(0).codePointCount(0, chunks.get(0).length()))
				.isEqualTo(KnowledgeChunker.CHUNK_CODE_POINTS);
		assertThat(chunks.get(1).codePointCount(0, chunks.get(1).length()))
				.isEqualTo(401);
		String overlap = chunks.get(0).substring(chunks.get(0).offsetByCodePoints(
				0, KnowledgeChunker.CHUNK_CODE_POINTS - KnowledgeChunker.OVERLAP_CODE_POINTS));
		assertThat(chunks.get(1)).startsWith(overlap);
		assertThat(String.join("", chunks.get(0),
				chunks.get(1).substring(chunks.get(1).offsetByCodePoints(
						0, KnowledgeChunker.OVERLAP_CODE_POINTS))))
				.isEqualTo(source);
	}

	@Test
	void rejectsEmptyAndOversizedDocuments() {
		assertThatThrownBy(() -> chunker.split("  "))
				.isInstanceOf(IllegalArgumentException.class);
		assertThatThrownBy(() -> chunker.split(String.valueOf((char) 0xD800)))
				.isInstanceOf(IllegalArgumentException.class);
		assertThatThrownBy(() -> chunker.split("a".repeat(KnowledgeChunker.MAX_DOCUMENT_CODE_POINTS + 1)))
				.isInstanceOf(IllegalArgumentException.class);
	}
}
