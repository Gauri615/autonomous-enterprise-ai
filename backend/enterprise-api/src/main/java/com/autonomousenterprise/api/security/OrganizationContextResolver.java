package com.autonomousenterprise.api.security;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Component;

@Component
public class OrganizationContextResolver {

	public OrganizationContext require(HttpServletRequest request) {
		Object context = request.getAttribute(OrganizationContextFilter.CONTEXT_ATTRIBUTE);
		if (context instanceof OrganizationContext organizationContext) {
			return organizationContext;
		}
		throw new OrganizationContextRequiredException();
	}
}
