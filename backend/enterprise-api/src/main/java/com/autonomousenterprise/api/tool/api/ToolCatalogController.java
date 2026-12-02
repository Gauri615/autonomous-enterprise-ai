package com.autonomousenterprise.api.tool.api;

import com.autonomousenterprise.api.correlation.CorrelationIdFilter;
import com.autonomousenterprise.api.security.OrganizationContextResolver;
import com.autonomousenterprise.api.support.api.ApiResponse;
import com.autonomousenterprise.api.tool.ToolPolicyService;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import org.slf4j.MDC;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/${enterprise.api.version}/tools")
public class ToolCatalogController {

	private final ToolPolicyService toolPolicyService;
	private final OrganizationContextResolver contextResolver;

	public ToolCatalogController(
			ToolPolicyService toolPolicyService, OrganizationContextResolver contextResolver) {
		this.toolPolicyService = toolPolicyService;
		this.contextResolver = contextResolver;
	}

	@GetMapping
	public ApiResponse<List<ToolSummaryResponse>> list(HttpServletRequest request) {
		return ApiResponse.resource(
				toolPolicyService.list(contextResolver.require(request)),
				MDC.get(CorrelationIdFilter.MDC_KEY));
	}
}
