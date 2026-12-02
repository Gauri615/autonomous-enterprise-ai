package com.autonomousenterprise.api.tool;

import com.autonomousenterprise.api.audit.AuditService;
import com.autonomousenterprise.api.persistence.audit.AuditEventResource;
import com.autonomousenterprise.api.persistence.identity.IdentityPrincipalStatus;
import com.autonomousenterprise.api.persistence.identity.OrganizationMembership;
import com.autonomousenterprise.api.persistence.identity.OrganizationMembershipStatus;
import com.autonomousenterprise.api.persistence.identity.OrganizationRepository;
import com.autonomousenterprise.api.persistence.identity.OrganizationStatus;
import com.autonomousenterprise.api.persistence.support.SupportRequestConflictException;
import com.autonomousenterprise.api.persistence.tool.OrganizationToolPolicy;
import com.autonomousenterprise.api.persistence.tool.OrganizationToolPolicyRepository;
import com.autonomousenterprise.api.persistence.tool.ToolDefinition;
import com.autonomousenterprise.api.persistence.tool.ToolDefinitionRepository;
import com.autonomousenterprise.api.persistence.tool.ToolDefinitionStatus;
import com.autonomousenterprise.api.security.OrganizationContext;
import com.autonomousenterprise.api.security.TenantAuthorizationService;
import com.autonomousenterprise.api.tool.api.ConfigureToolPolicyRequest;
import com.autonomousenterprise.api.tool.api.ToolPolicyResponse;
import com.autonomousenterprise.api.tool.api.ToolSummaryResponse;
import java.time.Instant;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class ToolPolicyService {

	private final TenantAuthorizationService authorizationService;
	private final OrganizationRepository organizationRepository;
	private final ToolDefinitionRepository definitionRepository;
	private final OrganizationToolPolicyRepository policyRepository;
	private final com.autonomousenterprise.api.persistence.identity.OrganizationMembershipRepository membershipRepository;
	private final AuditService auditService;

	public ToolPolicyService(
			TenantAuthorizationService authorizationService,
			OrganizationRepository organizationRepository,
			ToolDefinitionRepository definitionRepository,
			OrganizationToolPolicyRepository policyRepository,
			com.autonomousenterprise.api.persistence.identity.OrganizationMembershipRepository membershipRepository,
			AuditService auditService) {
		this.authorizationService = authorizationService;
		this.organizationRepository = organizationRepository;
		this.definitionRepository = definitionRepository;
		this.policyRepository = policyRepository;
		this.membershipRepository = membershipRepository;
		this.auditService = auditService;
	}

	@Transactional
	public ToolPolicyResponse configure(
			OrganizationContext context, String toolKey, ConfigureToolPolicyRequest request) {
		authorizationService.requirePermission(context, "tools:configure");
		if (!ToolRegistry.TOOL_KEY.equals(toolKey)) {
			throw new ResponseStatusException(HttpStatus.NOT_FOUND);
		}
		var organization = organizationRepository.findForUpdate(context.organizationId())
				.filter(candidate -> candidate.getStatus() == OrganizationStatus.ACTIVE)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN));
		OrganizationMembership actor = membershipRepository.findForUpdate(
						context.organizationId(), context.membershipId(), OrganizationMembershipStatus.ACTIVE)
				.filter(candidate -> candidate.getIdentityPrincipal().getIdentityPrincipalId()
								.equals(context.identityPrincipalId())
						&& candidate.getIdentityPrincipal().getStatus() == IdentityPrincipalStatus.ACTIVE
						&& candidate.getOrganization().getStatus() == OrganizationStatus.ACTIVE)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN));
		ToolDefinition definition = definitionRepository
				.findByToolKeyAndVersionAndStatus(
						ToolRegistry.TOOL_KEY, ToolRegistry.TOOL_VERSION, ToolDefinitionStatus.ACTIVE)
				.filter(ToolDefinition::isSimulatedOnly)
				.orElseThrow(() -> new ResponseStatusException(
						HttpStatus.SERVICE_UNAVAILABLE, "The approved simulated tool is unavailable."));
		OrganizationToolPolicy latest = policyRepository
				.findTopById_OrganizationIdAndId_ToolDefinitionIdOrderById_PolicyVersionDesc(
						context.organizationId(), definition.getToolDefinitionId())
				.orElse(null);
		int version = latest == null ? 1 : Math.addExact(latest.getId().getPolicyVersion(), 1);
		OrganizationToolPolicy policy = policyRepository.saveAndFlush(new OrganizationToolPolicy(
				organization.getOrganizationId(),
				definition.getToolDefinitionId(),
				version,
				request.enabled(),
				actor.getMembershipId(),
				Instant.now()));
		auditService.recordTenant(
				context,
				"tool.policy.created",
				"success",
				"{\"enabled\":" + request.enabled() + ",\"approvalRequired\":true}",
				AuditEventResource.toolPolicy(definition.getToolDefinitionId(), version));
		return new ToolPolicyResponse(
				definition.getToolKey(),
				definition.getVersion(),
				definition.getToolDefinitionId(),
				policy.getId().getPolicyVersion(),
				policy.isEnabled(),
				policy.isApprovalRequired(),
				policy.getCreatedAt());
	}

	@Transactional(readOnly = true)
	public List<ToolSummaryResponse> list(OrganizationContext context) {
		authorizationService.requirePermission(context, "approvals:create");
		return policyRepository.findLatestEnabledSimulations(
						context.organizationId(), ToolDefinitionStatus.ACTIVE)
				.stream()
				.map(policy -> definitionRepository.findById(policy.getId().getToolDefinitionId())
						.orElseThrow(() -> new IllegalStateException("Tool policy definition is missing.")))
				.map(definition -> new ToolSummaryResponse(
						definition.getToolKey(),
						definition.getVersion(),
						"Simulate a bounded support diagnostic recommendation.",
						true,
						"Simulation only; no enterprise system is changed."))
				.toList();
	}

}
