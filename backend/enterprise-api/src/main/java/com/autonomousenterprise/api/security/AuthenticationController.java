package com.autonomousenterprise.api.security;

import com.autonomousenterprise.api.correlation.CorrelationIdFilter;
import com.autonomousenterprise.api.error.ApiErrorResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/${enterprise.api.version}/auth")
public class AuthenticationController {

	private final OrganizationContextService organizationContextService;
	private final OrganizationContextSession organizationContextSession;

	public AuthenticationController(
			OrganizationContextService organizationContextService,
			OrganizationContextSession organizationContextSession) {
		this.organizationContextService = organizationContextService;
		this.organizationContextSession = organizationContextSession;
	}

	@GetMapping("/csrf")
	public CsrfTokenResponse csrfToken(HttpServletRequest request) {
		CsrfToken token = (CsrfToken) request.getAttribute(CsrfToken.class.getName());
		if (token == null) {
			throw new IllegalStateException("CSRF token is unavailable.");
		}
		return new CsrfTokenResponse(token.getHeaderName(), token.getParameterName(), token.getToken());
	}

	@GetMapping("/session")
	public AuthenticatedSessionResponse session(
			@AuthenticationPrincipal IdentityOidcUser principal) {
		return new AuthenticatedSessionResponse(principal.getIdentityPrincipalId());
	}

	@GetMapping("/organization-context/options")
	public List<OrganizationMembershipOptionResponse> organizationOptions(
			@AuthenticationPrincipal IdentityOidcUser principal) {
		return organizationContextService.listActiveMemberships(principal.getIdentityPrincipalId())
				.stream()
				.map(option -> new OrganizationMembershipOptionResponse(
						option.membershipId(), option.organizationId(), option.organizationName()))
				.toList();
	}

	@GetMapping("/organization-context")
	public OrganizationContextResponse organizationContext(
			@AuthenticationPrincipal IdentityOidcUser principal,
			HttpServletRequest request) {
		UUID membershipId = organizationContextSession.selectedMembershipId(request);
		if (membershipId == null) {
			throw new OrganizationContextRequiredException();
		}
		try {
			return toResponse(organizationContextService.resolveSelectedMembership(
					principal.getIdentityPrincipalId(), membershipId));
		}
		catch (OrganizationAccessDeniedException | OrganizationMembershipNotFoundException exception) {
			organizationContextSession.clear(request);
			throw exception;
		}
	}

	@PutMapping("/organization-context")
	public OrganizationContextResponse selectOrganizationContext(
			@AuthenticationPrincipal IdentityOidcUser principal,
			@Valid @RequestBody SelectOrganizationContextRequest selection,
			HttpServletRequest request) {
		organizationContextSession.clear(request);
		OrganizationContext context = organizationContextService.selectMembership(
				principal.getIdentityPrincipalId(), selection.membershipId());
		organizationContextSession.select(request, context.membershipId());
		return toResponse(context);
	}

	@DeleteMapping("/organization-context")
	public ResponseEntity<Void> clearOrganizationContext(HttpServletRequest request) {
		organizationContextSession.clear(request);
		return ResponseEntity.noContent().build();
	}

	@GetMapping("/login-failed")
	public ResponseEntity<ApiErrorResponse> loginFailed(HttpServletRequest request) {
		ApiErrorResponse body = new ApiErrorResponse(
				Instant.now(),
				HttpStatus.UNAUTHORIZED.value(),
				"AUTHENTICATION_FAILED",
				"Authentication could not be completed.",
				request.getRequestURI(),
				MDC.get(CorrelationIdFilter.MDC_KEY),
				List.of());
		return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
				.header("Cache-Control", "no-store")
				.body(body);
	}

	public record CsrfTokenResponse(String headerName, String parameterName, String token) {
	}

	public record AuthenticatedSessionResponse(UUID identityPrincipalId) {
	}

	public record OrganizationMembershipOptionResponse(
			UUID membershipId, UUID organizationId, String organizationName) {
	}

	public record OrganizationContextResponse(UUID organizationId, UUID membershipId, String organizationName) {
	}

	public record SelectOrganizationContextRequest(@NotNull UUID membershipId) {
	}

	private OrganizationContextResponse toResponse(OrganizationContext context) {
		return new OrganizationContextResponse(
				context.organizationId(), context.membershipId(), context.organizationName());
	}
}
