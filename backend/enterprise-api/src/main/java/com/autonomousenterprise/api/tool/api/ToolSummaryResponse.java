package com.autonomousenterprise.api.tool.api;

public record ToolSummaryResponse(
		String toolKey,
		String version,
		String description,
		boolean approvalRequired,
		String simulationLabel) {
}
