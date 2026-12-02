package com.autonomousenterprise.api.audit.api;

import com.autonomousenterprise.api.audit.AuditReadService;
import com.autonomousenterprise.api.correlation.CorrelationIdFilter;
import com.autonomousenterprise.api.security.OrganizationContextResolver;
import com.autonomousenterprise.api.support.api.ApiResponse;
import com.autonomousenterprise.api.persistence.audit.AuditEvent;
import com.autonomousenterprise.api.support.SupportRequestPage;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.util.List;
import java.util.UUID;
import org.slf4j.MDC;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping("/api/${enterprise.api.version}/audit-events")
public class AuditController {

	private final AuditReadService auditReadService;
	private final OrganizationContextResolver contextResolver;

	public AuditController(AuditReadService auditReadService, OrganizationContextResolver contextResolver) {
		this.auditReadService = auditReadService;
		this.contextResolver = contextResolver;
	}

	@GetMapping
	public ApiResponse<List<AuditEventResponse>> list(
			@RequestParam(defaultValue = "50") @Min(1) @Max(100) int limit,
			@RequestParam(required = false) String cursor,
			HttpServletRequest request) {
		SupportRequestPage<AuditEvent> page = auditReadService.list(
				contextResolver.require(request), limit, cursor);
		List<AuditEventResponse> events = page.data().stream().map(AuditEventResponse::from).toList();
		return ApiResponse.page(events, MDC.get(CorrelationIdFilter.MDC_KEY), limit, page.nextCursor());
	}

	@GetMapping("/{eventId}")
	public ApiResponse<AuditEventResponse> get(
			@PathVariable UUID eventId, HttpServletRequest request) {
		AuditEvent event = auditReadService.get(contextResolver.require(request), eventId);
		return ApiResponse.resource(AuditEventResponse.from(event), MDC.get(CorrelationIdFilter.MDC_KEY));
	}
}
