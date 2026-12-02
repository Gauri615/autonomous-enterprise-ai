package com.autonomousenterprise.api.tool.api;

import com.autonomousenterprise.api.correlation.CorrelationIdFilter;
import com.autonomousenterprise.api.security.OrganizationContextResolver;
import com.autonomousenterprise.api.support.api.ApiResponse;
import com.autonomousenterprise.api.tool.ToolPolicyService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/${enterprise.api.version}/tool-policies")
public class ToolPolicyController {

	private final ToolPolicyService toolPolicyService;
	private final OrganizationContextResolver contextResolver;

	public ToolPolicyController(
			ToolPolicyService toolPolicyService, OrganizationContextResolver contextResolver) {
		this.toolPolicyService = toolPolicyService;
		this.contextResolver = contextResolver;
	}

	@PostMapping("/{toolKey}")
	@ResponseStatus(HttpStatus.CREATED)
	public ApiResponse<ToolPolicyResponse> configure(
			@PathVariable String toolKey,
			@Valid @RequestBody ConfigureToolPolicyRequest request,
			HttpServletRequest servletRequest) {
		return ApiResponse.resource(
				toolPolicyService.configure(contextResolver.require(servletRequest), toolKey, request),
				MDC.get(CorrelationIdFilter.MDC_KEY));
	}
}
