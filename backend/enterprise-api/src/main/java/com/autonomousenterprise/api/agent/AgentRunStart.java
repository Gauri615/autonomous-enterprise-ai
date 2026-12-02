package com.autonomousenterprise.api.agent;

import com.autonomousenterprise.api.ai.AnalysisResponse;
import com.autonomousenterprise.api.persistence.agent.AgentRunStatus;
import java.time.Instant;
import java.util.UUID;

public record AgentRunStart(
		UUID requestId,
		UUID agentRunId,
		AgentRunStatus status,
		int configVersion,
		int attemptNumber,
		String title,
		String description,
		int maxRetrievalResults,
		boolean allowTroubleshooting,
		AnalysisResponse replayResult,
		UUID resultMessageId,
		Instant startedAt,
		Instant completedAt) {

	public boolean isReplay() {
		return replayResult != null;
	}
}
