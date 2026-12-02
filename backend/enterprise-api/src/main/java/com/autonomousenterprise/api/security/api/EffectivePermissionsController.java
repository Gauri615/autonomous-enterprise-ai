package com.autonomousenterprise.api.security.api;

import com.autonomousenterprise.api.correlation.CorrelationIdFilter;
import com.autonomousenterprise.api.security.OrganizationContextResolver;
import com.autonomousenterprise.api.security.TenantAuthorizationService;
import com.autonomousenterprise.api.support.api.ApiResponse;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.MDC;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/${enterprise.api.version}/permissions")
public class EffectivePermissionsController {

	private final OrganizationContextResolver contextResolver;
	private final TenantAuthorizationService authorizationService;

	public EffectivePermissionsController(
			OrganizationContextResolver contextResolver,
			TenantAuthorizationService authorizationService) {
		this.contextResolver = contextResolver;
		this.authorizationService = authorizationService;
	}

	@GetMapping
	public ApiResponse<EffectivePermissionsResponse> getEffectivePermissions(
			HttpServletRequest servletRequest) {
		var context = contextResolver.require(servletRequest);
		var response = new EffectivePermissionsResponse(
				context.organizationId(),
				context.membershipId(),
				authorizationService.effectivePermissionKeys(context));
		return ApiResponse.resource(response, MDC.get(CorrelationIdFilter.MDC_KEY));
	}
}
