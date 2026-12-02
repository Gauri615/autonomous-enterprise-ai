package com.autonomousenterprise.api.knowledge;

import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class FixedWidthKnowledgeChunker implements KnowledgeChunker {

	@Override
	public List<String> split(String content) {
		if (content == null || content.isBlank()) {
			throw new IllegalArgumentException("Document content is required.");
		}
		if (!hasValidSurrogatePairs(content)) {
			throw new IllegalArgumentException("Document content contains malformed Unicode.");
		}
		int length = content.codePointCount(0, content.length());
		if (length > MAX_DOCUMENT_CODE_POINTS) {
			throw new IllegalArgumentException("Document content exceeds the supported size.");
		}

		List<String> chunks = new ArrayList<>();
		for (int start = 0; start < length;) {
			int end = Math.min(start + CHUNK_CODE_POINTS, length);
			chunks.add(content.substring(
					content.offsetByCodePoints(0, start),
					content.offsetByCodePoints(0, end)));
			if (end == length) {
				break;
			}
			start = end - OVERLAP_CODE_POINTS;
		}
		return List.copyOf(chunks);
	}

	private boolean hasValidSurrogatePairs(String content) {
		for (int index = 0; index < content.length(); index++) {
			char character = content.charAt(index);
			if (Character.isHighSurrogate(character)) {
				if (index + 1 == content.length() || !Character.isLowSurrogate(content.charAt(index + 1))) {
					return false;
				}
				index++;
			}
			else if (Character.isLowSurrogate(character)) {
				return false;
			}
		}
		return true;
	}
}
