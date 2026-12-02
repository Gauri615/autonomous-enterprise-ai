package com.autonomousenterprise.api.identity.api;

import com.autonomousenterprise.api.correlation.CorrelationIdFilter;
import com.autonomousenterprise.api.identity.OrganizationMembershipDirectoryService;
import com.autonomousenterprise.api.security.OrganizationContextResolver;
import com.autonomousenterprise.api.support.api.ApiResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.util.List;
import org.slf4j.MDC;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping("/api/${enterprise.api.version}/organization-memberships")
public class OrganizationMembershipDirectoryController {

	private final OrganizationContextResolver contextResolver;
	private final OrganizationMembershipDirectoryService directoryService;

	public OrganizationMembershipDirectoryController(
			OrganizationContextResolver contextResolver,
			OrganizationMembershipDirectoryService directoryService) {
		this.contextResolver = contextResolver;
		this.directoryService = directoryService;
	}

	@GetMapping
	public ApiResponse<List<OrganizationMembershipDirectoryEntry>> list(
			@RequestParam(defaultValue = "20") @Min(1) @Max(100) int limit,
			@RequestParam(required = false) String cursor,
			HttpServletRequest servletRequest) {
		var page = directoryService.list(contextResolver.require(servletRequest), limit, cursor);
		return ApiResponse.page(page.data(), MDC.get(CorrelationIdFilter.MDC_KEY), limit, page.nextCursor());
	}
}
