package com.autonomousenterprise.api.tool.api;

import com.autonomousenterprise.api.correlation.CorrelationIdFilter;
import com.autonomousenterprise.api.security.OrganizationContextResolver;
import com.autonomousenterprise.api.support.api.ApiResponse;
import com.autonomousenterprise.api.tool.ApprovalService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/${enterprise.api.version}")
public class ApprovalController {

	private final ApprovalService approvalService;
	private final OrganizationContextResolver contextResolver;
	private final String apiVersion;

	public ApprovalController(
			ApprovalService approvalService,
			OrganizationContextResolver contextResolver,
			@Value("${enterprise.api.version}") String apiVersion) {
		this.approvalService = approvalService;
		this.contextResolver = contextResolver;
		this.apiVersion = apiVersion;
	}

	@PostMapping("/support-requests/{requestId}/approvals")
	public ResponseEntity<ApiResponse<ApprovalResponse>> create(
			@PathVariable UUID requestId,
			@Valid @RequestBody CreateApprovalRequest command,
			@RequestHeader("Idempotency-Key") String idempotencyKey,
			HttpServletRequest servletRequest) {
		ApprovalResponse approval = approvalService.create(
				contextResolver.require(servletRequest), requestId, command, idempotencyKey);
		URI location = ServletUriComponentsBuilder.fromCurrentContextPath()
				.path("/api/{version}/approvals/{approvalId}")
				.buildAndExpand(apiVersion, approval.approvalId())
				.toUri();
		return ResponseEntity.status(HttpStatus.CREATED)
				.location(location)
				.body(ApiResponse.resource(approval, correlationId()));
	}

	@GetMapping("/approvals")
	public ApiResponse<List<ApprovalResponse>> list(
			@RequestParam(required = false) com.autonomousenterprise.api.persistence.tool.ApprovalStatus status,
			@RequestParam(defaultValue = "50") int limit,
			HttpServletRequest servletRequest) {
		return ApiResponse.resource(
				approvalService.list(contextResolver.require(servletRequest), status, limit),
				correlationId());
	}

	@GetMapping("/approvals/{approvalId}")
	public ApiResponse<ApprovalResponse> get(
			@PathVariable UUID approvalId,
			HttpServletRequest servletRequest) {
		return ApiResponse.resource(
				approvalService.get(contextResolver.require(servletRequest), approvalId),
				correlationId());
	}

	@PostMapping("/approvals/{approvalId}/approve")
	public ApiResponse<ApprovalResponse> approve(
			@PathVariable UUID approvalId,
			@Valid @RequestBody ApprovalDecisionRequest decision,
			HttpServletRequest servletRequest) {
		if (decision.decision() != ApprovalDecisionRequest.Decision.APPROVE) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The decision must be approve.");
		}
		ApprovalResponse response = approvalService.decide(
				contextResolver.require(servletRequest), approvalId, decision.decision());
		if ("expired".equals(response.status())) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "The approval has expired.");
		}
		return ApiResponse.resource(response, correlationId());
	}

	@PostMapping("/approvals/{approvalId}/reject")
	public ApiResponse<ApprovalResponse> reject(
			@PathVariable UUID approvalId,
			@Valid @RequestBody ApprovalDecisionRequest decision,
			HttpServletRequest servletRequest) {
		if (decision.decision() != ApprovalDecisionRequest.Decision.REJECT) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The decision must be reject.");
		}
		ApprovalResponse response = approvalService.decide(
				contextResolver.require(servletRequest), approvalId, decision.decision());
		if ("expired".equals(response.status())) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "The approval has expired.");
		}
		return ApiResponse.resource(response, correlationId());
	}

	private String correlationId() {
		return MDC.get(CorrelationIdFilter.MDC_KEY);
	}
}
