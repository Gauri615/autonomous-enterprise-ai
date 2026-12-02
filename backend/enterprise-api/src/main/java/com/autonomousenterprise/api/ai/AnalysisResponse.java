package com.autonomousenterprise.api.ai;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;

public record AnalysisResponse(
		@NotNull UUID requestId,
		@NotNull UUID agentRunId,
		@NotNull Recommendation recommendation,
		@NotNull DecisionReason decisionReason,
		@NotBlank @Size(max = 8000) String answer,
		@NotNull @Size(max = 5) List<@NotBlank @Size(max = 2000) String> suggestions,
		@NotNull @Size(max = 20) List<@NotNull AnalysisCitation> sources) {

	public enum Recommendation {
		answer,
		clarify,
		escalate
	}

	public enum DecisionReason {
		supported_information,
		insufficient_evidence,
		sensitive_request,
		conflicting_evidence,
		uncertain,
		clarification_required,
		human_review_required
	}
}
