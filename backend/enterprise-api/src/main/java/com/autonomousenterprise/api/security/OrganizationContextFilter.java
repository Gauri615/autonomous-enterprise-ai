package com.autonomousenterprise.api.security;

import com.autonomousenterprise.api.util.ApiPathMatcher;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.dao.DataAccessException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.InsufficientAuthenticationException;
import org.springframework.web.filter.OncePerRequestFilter;

public class OrganizationContextFilter extends OncePerRequestFilter {

	public static final String CONTEXT_ATTRIBUTE = OrganizationContextFilter.class.getName() + ".context";

	private final OrganizationContextService organizationContextService;
	private final OrganizationContextSession organizationContextSession;
	private final ApiSecurityErrorHandler apiSecurityErrorHandler;
	private final String apiBasePath;

	public OrganizationContextFilter(
			OrganizationContextService organizationContextService,
			OrganizationContextSession organizationContextSession,
			ApiSecurityErrorHandler apiSecurityErrorHandler,
			String apiVersion) {
		this.organizationContextService = organizationContextService;
		this.organizationContextSession = organizationContextSession;
		this.apiSecurityErrorHandler = apiSecurityErrorHandler;
		this.apiBasePath = "/api/" + apiVersion;
	}

	@Override
	protected boolean shouldNotFilter(HttpServletRequest request) {
		if (!ApiPathMatcher.isApiRequest(request)) {
			return true;
		}
		String requestPath = request.getRequestURI().substring(request.getContextPath().length());
		return requestPath.equals(apiBasePath + "/meta")
				|| requestPath.equals(apiBasePath + "/auth")
				|| requestPath.startsWith(apiBasePath + "/auth/");
	}

	@Override
	protected void doFilterInternal(
			HttpServletRequest request,
			HttpServletResponse response,
			FilterChain filterChain) throws ServletException, IOException {
		var authentication = SecurityContextHolder.getContext().getAuthentication();
		if (authentication == null || !authentication.isAuthenticated()
				|| !(authentication.getPrincipal() instanceof IdentityOidcUser principal)) {
			apiSecurityErrorHandler.commence(
					request, response, new InsufficientAuthenticationException("Authentication is required."));
			return;
		}

		var membershipId = organizationContextSession.selectedMembershipId(request);
		if (membershipId == null) {
			apiSecurityErrorHandler.organizationContextRequired(request, response);
			return;
		}

		OrganizationContext context;
		try {
			context = organizationContextService.resolveSelectedMembership(
					principal.getIdentityPrincipalId(), membershipId);
		}
		catch (OrganizationAccessDeniedException | OrganizationMembershipNotFoundException exception) {
			organizationContextSession.clear(request);
			apiSecurityErrorHandler.organizationAccessDenied(request, response);
			return;
		}
		catch (DataAccessException exception) {
			apiSecurityErrorHandler.authorizationUnavailable(request, response);
			return;
		}
		request.setAttribute(CONTEXT_ATTRIBUTE, context);
		filterChain.doFilter(request, response);
	}
}
