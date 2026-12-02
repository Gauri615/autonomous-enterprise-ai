package com.autonomousenterprise.api.tool.api;

import com.fasterxml.jackson.databind.JsonNode;
import com.autonomousenterprise.api.persistence.tool.ToolExecution;
import com.autonomousenterprise.api.tool.ToolRegistry;
import java.time.Instant;
import java.util.Locale;
import java.util.UUID;

public record ToolExecutionResponse(
		UUID executionId,
		UUID approvalId,
		UUID requestId,
		String status,
		JsonNode result,
		Instant startedAt,
		Instant completedAt) {

	public static ToolExecutionResponse from(ToolExecution execution, ToolRegistry registry) {
		return new ToolExecutionResponse(
				execution.getExecutionId(),
				execution.getApprovalId(),
				execution.getRequestId(),
				execution.getStatus().name().toLowerCase(Locale.ROOT),
				execution.getResultMetadata() == null
						? null
						: registry.parseResult(execution.getResultMetadata()),
				execution.getStartedAt(),
				execution.getCompletedAt());
	}
}
