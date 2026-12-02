package com.autonomousenterprise.api.agent;

import static org.assertj.core.api.Assertions.assertThat;

import com.autonomousenterprise.api.ai.AnalysisResponse;
import com.autonomousenterprise.api.ai.AnalysisResponse.DecisionReason;
import com.autonomousenterprise.api.ai.AnalysisResponse.Recommendation;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class AgentRunDecisionValidationTests {

	private static final UUID REQUEST_ID = UUID.fromString("22222222-2222-4222-8222-222222222222");
	private static final UUID RUN_ID = UUID.fromString("44444444-4444-4444-8444-444444444444");

	@Test
	void rejectsInformationalRecommendationForSensitiveReason() {
		assertThat(AgentRunPersistenceService.hasConsistentDecision(
				response(Recommendation.answer, DecisionReason.sensitive_request)))
				.isFalse();
	}

	@Test
	void acceptsOnlyMatchingAnswerClarificationAndEscalationReasons() {
		assertThat(AgentRunPersistenceService.hasConsistentDecision(
				response(Recommendation.answer, DecisionReason.supported_information)))
				.isTrue();
		assertThat(AgentRunPersistenceService.hasConsistentDecision(
				response(Recommendation.clarify, DecisionReason.clarification_required)))
				.isTrue();
		assertThat(AgentRunPersistenceService.hasConsistentDecision(
				response(Recommendation.escalate, DecisionReason.insufficient_evidence)))
				.isTrue();
	}

	private AnalysisResponse response(Recommendation recommendation, DecisionReason reason) {
		return new AnalysisResponse(REQUEST_ID, RUN_ID, recommendation, reason, "Outcome", List.of(), List.of());
	}
}
