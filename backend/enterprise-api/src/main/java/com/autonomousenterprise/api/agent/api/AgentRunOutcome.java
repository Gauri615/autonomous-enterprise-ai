package com.autonomousenterprise.api.agent.api;

import com.autonomousenterprise.api.ai.AnalysisResponse;
import com.autonomousenterprise.api.persistence.agent.AgentRun;
import com.autonomousenterprise.api.persistence.agent.AgentRunStatus;
import java.time.Instant;
import java.util.UUID;

public record AgentRunOutcome(
		UUID requestId,
		UUID agentRunId,
		AgentRunStatus status,
		int configVersion,
		AnalysisResponse result,
		UUID resultMessageId,
		Instant startedAt,
		Instant completedAt) {

	public static AgentRunOutcome from(AgentRun run, AnalysisResponse result) {
		return new AgentRunOutcome(
				run.getRequestId(),
				run.getAgentRunId(),
				run.getStatus(),
				run.getConfigVersion(),
				result,
				run.getResultMessageId(),
				run.getStartedAt(),
				run.getCompletedAt());
	}
}
