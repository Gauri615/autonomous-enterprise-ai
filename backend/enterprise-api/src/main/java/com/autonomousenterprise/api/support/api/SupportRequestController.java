package com.autonomousenterprise.api.support.api;

import com.autonomousenterprise.api.ai.SupportAnalysisRequest;
import com.autonomousenterprise.api.ai.SupportAnalysisService;
import com.autonomousenterprise.api.agent.AgentRunPersistenceService;
import com.autonomousenterprise.api.agent.api.AgentRunOutcome;
import com.autonomousenterprise.api.agent.api.AgentRunStatusResponse;
import com.autonomousenterprise.api.correlation.CorrelationIdFilter;
import com.autonomousenterprise.api.security.OrganizationContextResolver;
import com.autonomousenterprise.api.support.SupportRequestService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.net.URI;
import java.util.List;
import java.util.UUID;
import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

@Validated
@RestController
@RequestMapping("/api/${enterprise.api.version}/support-requests")
public class SupportRequestController {

	private final OrganizationContextResolver organizationContextResolver;
	private final SupportRequestService supportRequestService;
	private final SupportAnalysisService supportAnalysisService;
	private final AgentRunPersistenceService agentRunPersistenceService;

	public SupportRequestController(
			OrganizationContextResolver organizationContextResolver,
			SupportRequestService supportRequestService,
			SupportAnalysisService supportAnalysisService,
			AgentRunPersistenceService agentRunPersistenceService) {
		this.organizationContextResolver = organizationContextResolver;
		this.supportRequestService = supportRequestService;
		this.supportAnalysisService = supportAnalysisService;
		this.agentRunPersistenceService = agentRunPersistenceService;
	}

	@PostMapping
	public ResponseEntity<ApiResponse<SupportRequestDetail>> create(
			@Valid @RequestBody CreateSupportRequestRequest request,
			@RequestHeader("Idempotency-Key") String idempotencyKey,
			HttpServletRequest servletRequest) {
		var context = organizationContextResolver.require(servletRequest);
		SupportRequestDetail created = supportRequestService.create(context, request, idempotencyKey);
		URI location = ServletUriComponentsBuilder.fromCurrentRequestUri()
				.path("/{requestId}")
				.buildAndExpand(created.requestId())
				.toUri();
		return ResponseEntity.created(location)
				.body(ApiResponse.resource(created, correlationId()));
	}

	@GetMapping
	public ApiResponse<List<SupportRequestSummary>> list(
			@RequestParam(defaultValue = "20") @Min(1) @Max(100) int limit,
			@RequestParam(required = false) String cursor,
			@RequestParam(required = false) String status,
			HttpServletRequest servletRequest) {
		var page = supportRequestService.list(
				organizationContextResolver.require(servletRequest), limit, cursor, status);
		return ApiResponse.page(page.data(), correlationId(), limit, page.nextCursor());
	}

	@GetMapping("/{requestId}")
	public ApiResponse<SupportRequestDetail> get(
			@PathVariable UUID requestId, HttpServletRequest servletRequest) {
		SupportRequestDetail detail = supportRequestService.get(
				organizationContextResolver.require(servletRequest), requestId);
		return ApiResponse.resource(detail, correlationId());
	}

	@PostMapping("/{requestId}/analysis")
	public ApiResponse<AgentRunOutcome> analyze(
			@PathVariable UUID requestId,
			@Valid @RequestBody SupportAnalysisRequest options,
			@RequestHeader("Idempotency-Key") String idempotencyKey,
			HttpServletRequest servletRequest) {
		AgentRunOutcome result = supportAnalysisService.analyze(
				organizationContextResolver.require(servletRequest),
				requestId,
				options,
				idempotencyKey,
				correlationId());
		return ApiResponse.resource(result, correlationId());
	}

	@GetMapping("/{requestId}/agent-runs/{agentRunId}")
	public ApiResponse<AgentRunStatusResponse> getAgentRun(
			@PathVariable UUID requestId,
			@PathVariable UUID agentRunId,
			HttpServletRequest servletRequest) {
		return ApiResponse.resource(
				agentRunPersistenceService.getStatus(
						organizationContextResolver.require(servletRequest), requestId, agentRunId),
				correlationId());
	}

	@GetMapping("/{requestId}/analysis-results")
	public ApiResponse<List<AgentRunOutcome>> getAnalysisHistory(
			@PathVariable UUID requestId,
			@RequestParam(defaultValue = "20") @Min(1) @Max(100) int limit,
			@RequestParam(required = false) String cursor,
			HttpServletRequest servletRequest) {
		var page = agentRunPersistenceService.getAnalysisHistory(
				organizationContextResolver.require(servletRequest), requestId, limit, cursor);
		return ApiResponse.page(page.data(), correlationId(), limit, page.nextCursor());
	}

	@PatchMapping("/{requestId}")
	public ApiResponse<SupportRequestDetail> updateStatus(
			@PathVariable UUID requestId,
			@Valid @RequestBody UpdateSupportRequestRequest update,
			HttpServletRequest servletRequest) {
		SupportRequestDetail detail = supportRequestService.updateStatus(
				organizationContextResolver.require(servletRequest), requestId, update);
		return ApiResponse.resource(detail, correlationId());
	}

	@PatchMapping("/{requestId}/assignment")
	public ApiResponse<SupportRequestDetail> assign(
			@PathVariable UUID requestId,
			@Valid @RequestBody AssignSupportRequestRequest assignment,
			HttpServletRequest servletRequest) {
		SupportRequestDetail detail = supportRequestService.assign(
				organizationContextResolver.require(servletRequest),
				requestId,
				assignment.assignedToMembershipId());
		return ApiResponse.resource(detail, correlationId());
	}

	@PostMapping("/{requestId}/close")
	public ApiResponse<SupportRequestDetail> close(
			@PathVariable UUID requestId, HttpServletRequest servletRequest) {
		SupportRequestDetail detail = supportRequestService.close(
				organizationContextResolver.require(servletRequest), requestId);
		return ApiResponse.resource(detail, correlationId());
	}

	@GetMapping("/{requestId}/messages")
	public ApiResponse<List<RequestMessageResponse>> listMessages(
			@PathVariable UUID requestId,
			@RequestParam(defaultValue = "20") @Min(1) @Max(100) int limit,
			@RequestParam(required = false) String cursor,
			@RequestParam(required = false) String messageKind,
			HttpServletRequest servletRequest) {
		var page = supportRequestService.listMessages(
				organizationContextResolver.require(servletRequest),
				requestId,
				limit,
				cursor,
				messageKind);
		return ApiResponse.page(page.data(), correlationId(), limit, page.nextCursor());
	}

	@PostMapping("/{requestId}/messages")
	public ResponseEntity<ApiResponse<RequestMessageResponse>> createMessage(
			@PathVariable UUID requestId,
			@Valid @RequestBody CreateRequestMessageRequest request,
			@RequestHeader("Idempotency-Key") String idempotencyKey,
			HttpServletRequest servletRequest) {
		RequestMessageResponse created = supportRequestService.createMessage(
				organizationContextResolver.require(servletRequest),
				requestId,
				request,
				idempotencyKey);
		return ResponseEntity.status(HttpStatus.CREATED)
				.body(ApiResponse.resource(created, correlationId()));
	}

	private String correlationId() {
		return MDC.get(CorrelationIdFilter.MDC_KEY);
	}
}
