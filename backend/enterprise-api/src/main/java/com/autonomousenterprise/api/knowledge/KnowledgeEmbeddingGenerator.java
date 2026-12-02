package com.autonomousenterprise.api.knowledge;

import java.util.List;

public interface KnowledgeEmbeddingGenerator {

	List<EmbeddingVector> generateEmbeddings(List<String> contentChunks);

	record EmbeddingVector(List<Double> values) {

		public EmbeddingVector {
			values = List.copyOf(values);
			if (values.isEmpty() || values.stream().anyMatch(value -> !Double.isFinite(value))) {
				throw new IllegalArgumentException("Embedding vector must contain finite values.");
			}
		}
	}
}
