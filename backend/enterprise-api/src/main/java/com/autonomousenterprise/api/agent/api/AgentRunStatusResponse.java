package com.autonomousenterprise.api.agent.api;

import com.autonomousenterprise.api.persistence.agent.AgentRun;
import com.autonomousenterprise.api.persistence.agent.AgentRunStatus;
import java.time.Instant;
import java.util.UUID;

public record AgentRunStatusResponse(
		UUID requestId,
		UUID agentRunId,
		AgentRunStatus status,
		int configVersion,
		int attemptCount,
		Instant startedAt,
		Instant completedAt) {

	public static AgentRunStatusResponse from(AgentRun run, int attemptCount) {
		return new AgentRunStatusResponse(
				run.getRequestId(),
				run.getAgentRunId(),
				run.getStatus(),
				run.getConfigVersion(),
				attemptCount,
				run.getStartedAt(),
				run.getCompletedAt());
	}
}
