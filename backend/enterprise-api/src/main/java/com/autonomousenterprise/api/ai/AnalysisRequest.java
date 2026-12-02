package com.autonomousenterprise.api.ai;

import com.autonomousenterprise.api.knowledge.api.KnowledgeRetrievalResult;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;

public record AnalysisRequest(
		@NotNull UUID requestId,
		@NotNull UUID agentRunId,
		@NotBlank @Size(max = 32) String analysisMode,
		@NotBlank @Size(max = 12000) String question,
		boolean includeTroubleshooting,
		@NotNull @Size(max = 20) List<@Valid KnowledgeRetrievalResult> retrievedSources) {
}
