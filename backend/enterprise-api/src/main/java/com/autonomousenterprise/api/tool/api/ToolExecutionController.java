package com.autonomousenterprise.api.tool.api;

import com.autonomousenterprise.api.correlation.CorrelationIdFilter;
import com.autonomousenterprise.api.security.OrganizationContextResolver;
import com.autonomousenterprise.api.support.api.ApiResponse;
import com.autonomousenterprise.api.tool.ToolExecutionService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.util.List;
import java.util.UUID;
import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Validated
@RequestMapping("/api/${enterprise.api.version}/tool-executions")
public class ToolExecutionController {

	private final ToolExecutionService executionService;
	private final OrganizationContextResolver contextResolver;

	public ToolExecutionController(
			ToolExecutionService executionService, OrganizationContextResolver contextResolver) {
		this.executionService = executionService;
		this.contextResolver = contextResolver;
	}

	@PostMapping
	@ResponseStatus(HttpStatus.OK)
	public ApiResponse<ToolExecutionResponse> execute(
			@Valid @RequestBody CreateToolExecutionRequest request,
			@RequestHeader("Idempotency-Key") String idempotencyKey,
			HttpServletRequest servletRequest) {
		return ApiResponse.resource(
				executionService.execute(
						contextResolver.require(servletRequest),
						request.approvalId(),
						idempotencyKey,
						MDC.get(CorrelationIdFilter.MDC_KEY)),
				MDC.get(CorrelationIdFilter.MDC_KEY));
	}

	@GetMapping("/{executionId}")
	public ApiResponse<ToolExecutionResponse> get(
			@PathVariable UUID executionId, HttpServletRequest servletRequest) {
		return ApiResponse.resource(
				executionService.get(contextResolver.require(servletRequest), executionId),
				MDC.get(CorrelationIdFilter.MDC_KEY));
	}

	@GetMapping
	public ApiResponse<List<ToolExecutionHistoryResponse>> list(
			@RequestParam(defaultValue = "20") @Min(1) @Max(100) int limit,
			@RequestParam(required = false) String cursor,
			HttpServletRequest servletRequest) {
		var page = executionService.listHistory(
				contextResolver.require(servletRequest), limit, cursor);
		return ApiResponse.page(
				page.data(), MDC.get(CorrelationIdFilter.MDC_KEY), limit, page.nextCursor());
	}
}
