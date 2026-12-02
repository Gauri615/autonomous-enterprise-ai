package com.autonomousenterprise.api.agent;

import com.autonomousenterprise.api.agent.api.AgentConfigurationResponse;
import com.autonomousenterprise.api.agent.api.ConfigureAgentRequest;
import com.autonomousenterprise.api.persistence.agent.AgentDefinitionRepository;
import com.autonomousenterprise.api.persistence.agent.AgentDefinitionStatus;
import com.autonomousenterprise.api.persistence.agent.OrganizationAgentConfig;
import com.autonomousenterprise.api.persistence.agent.OrganizationAgentConfigRepository;
import com.autonomousenterprise.api.persistence.audit.AuditEvent;
import com.autonomousenterprise.api.persistence.audit.AuditEventRepository;
import com.autonomousenterprise.api.persistence.identity.IdentityPrincipalStatus;
import com.autonomousenterprise.api.persistence.identity.OrganizationMembership;
import com.autonomousenterprise.api.persistence.identity.OrganizationMembershipRepository;
import com.autonomousenterprise.api.persistence.identity.OrganizationMembershipStatus;
import com.autonomousenterprise.api.persistence.identity.OrganizationRepository;
import com.autonomousenterprise.api.persistence.identity.OrganizationStatus;
import com.autonomousenterprise.api.security.OrganizationAccessDeniedException;
import com.autonomousenterprise.api.security.OrganizationContext;
import com.autonomousenterprise.api.security.TenantAuthorizationService;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Instant;
import java.util.UUID;
import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class AgentConfigurationService {

	private static final String AGENT_KEY = "it-support";
	private static final String AGENT_VERSION = "1";
	private static final int DEFAULT_MAX_RETRIEVAL_RESULTS = 20;

	private final TenantAuthorizationService authorizationService;
	private final OrganizationRepository organizationRepository;
	private final OrganizationMembershipRepository membershipRepository;
	private final AgentDefinitionRepository definitionRepository;
	private final OrganizationAgentConfigRepository configRepository;
	private final AuditEventRepository auditEventRepository;
	private final ObjectMapper objectMapper;

	public AgentConfigurationService(
			TenantAuthorizationService authorizationService,
			OrganizationRepository organizationRepository,
			OrganizationMembershipRepository membershipRepository,
			AgentDefinitionRepository definitionRepository,
			OrganizationAgentConfigRepository configRepository,
			AuditEventRepository auditEventRepository,
			ObjectMapper objectMapper) {
		this.authorizationService = authorizationService;
		this.organizationRepository = organizationRepository;
		this.membershipRepository = membershipRepository;
		this.definitionRepository = definitionRepository;
		this.configRepository = configRepository;
		this.auditEventRepository = auditEventRepository;
		this.objectMapper = objectMapper;
	}

	@Transactional
	public AgentConfigurationResponse configure(
			OrganizationContext context, ConfigureAgentRequest request) {
		authorizationService.requirePermission(context, AgentPermissions.CONFIGURE);
		var organization = organizationRepository.findForUpdate(context.organizationId())
				.filter(candidate -> candidate.getStatus() == OrganizationStatus.ACTIVE)
				.orElseThrow(OrganizationAccessDeniedException::new);
		OrganizationMembership actor = membershipRepository
				.findByOrganization_OrganizationIdAndMembershipIdAndStatus(
						context.organizationId(),
						context.membershipId(),
						OrganizationMembershipStatus.ACTIVE)
				.filter(membership -> membership.getIdentityPrincipal().getStatus()
						== IdentityPrincipalStatus.ACTIVE)
				.orElseThrow(OrganizationAccessDeniedException::new);
		var definition = definitionRepository
				.findByAgentKeyAndVersionAndStatus(
						AGENT_KEY, AGENT_VERSION, AgentDefinitionStatus.ACTIVE)
				.orElseThrow(() -> new ResponseStatusException(
						HttpStatus.SERVICE_UNAVAILABLE, "Agent definition is unavailable."));

		Integer previousVersion = configRepository.findMaximumVersion(
				context.organizationId(), definition.getAgentDefinitionId());
		if (previousVersion != null && previousVersion == Integer.MAX_VALUE) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "Agent configuration version limit reached.");
		}
		int version = previousVersion == null ? 1 : previousVersion + 1;
		int maxRetrievalResults = request.maxRetrievalResults() == null
				? DEFAULT_MAX_RETRIEVAL_RESULTS
				: request.maxRetrievalResults();
		boolean allowTroubleshooting = Boolean.TRUE.equals(request.allowTroubleshooting());
		String overrides = serializeOverrides(maxRetrievalResults, allowTroubleshooting);
		Instant now = Instant.now();
		OrganizationAgentConfig configuration = configRepository.saveAndFlush(new OrganizationAgentConfig(
				organization,
				definition,
				version,
				request.enabled(),
				overrides,
				actor,
				now));
		auditEventRepository.save(AuditEvent.forMembership(
				organization,
				actor,
				"agent.configuration.created",
				"success",
				correlationId(),
				"{\"enabled\":" + request.enabled()
						+ ",\"configVersion\":" + version + "}",
				null,
				null,
				definition.getAgentDefinitionId(),
				version,
				now));
		return new AgentConfigurationResponse(
				definition.getAgentDefinitionId(),
				AGENT_KEY,
				AGENT_VERSION,
				version,
				configuration.isEnabled(),
				maxRetrievalResults,
				allowTroubleshooting,
				now);
	}

	private String serializeOverrides(int maxRetrievalResults, boolean allowTroubleshooting) {
		try {
			return objectMapper.writeValueAsString(new Overrides(maxRetrievalResults, allowTroubleshooting));
		}
		catch (JsonProcessingException exception) {
			throw new IllegalStateException("Agent configuration could not be serialized.", exception);
		}
	}

	private String correlationId() {
		String value = MDC.get("correlationId");
		return value == null || value.isBlank() ? UUID.randomUUID().toString() : value;
	}

	private record Overrides(int maxRetrievalResults, boolean allowTroubleshooting) {
	}
}
