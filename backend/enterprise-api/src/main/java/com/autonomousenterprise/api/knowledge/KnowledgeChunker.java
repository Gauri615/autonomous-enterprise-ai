package com.autonomousenterprise.api.knowledge;

import java.util.List;

public interface KnowledgeChunker {

	int CHUNK_CODE_POINTS = 2000;
	int OVERLAP_CODE_POINTS = 200;
	int MAX_DOCUMENT_CODE_POINTS = 200000;

	List<String> split(String content);
}
