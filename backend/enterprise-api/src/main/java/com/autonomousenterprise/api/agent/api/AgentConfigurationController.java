package com.autonomousenterprise.api.agent.api;

import com.autonomousenterprise.api.agent.AgentConfigurationService;
import com.autonomousenterprise.api.correlation.CorrelationIdFilter;
import com.autonomousenterprise.api.security.OrganizationContextResolver;
import com.autonomousenterprise.api.support.api.ApiResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.slf4j.MDC;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/${enterprise.api.version}/agent-configurations/it-support")
public class AgentConfigurationController {

	private final OrganizationContextResolver contextResolver;
	private final AgentConfigurationService configurationService;

	public AgentConfigurationController(
			OrganizationContextResolver contextResolver,
			AgentConfigurationService configurationService) {
		this.contextResolver = contextResolver;
		this.configurationService = configurationService;
	}

	@PostMapping
	public ApiResponse<AgentConfigurationResponse> configure(
			@Valid @RequestBody ConfigureAgentRequest request,
			HttpServletRequest servletRequest) {
		return ApiResponse.resource(
				configurationService.configure(contextResolver.require(servletRequest), request),
				MDC.get(CorrelationIdFilter.MDC_KEY));
	}
}
