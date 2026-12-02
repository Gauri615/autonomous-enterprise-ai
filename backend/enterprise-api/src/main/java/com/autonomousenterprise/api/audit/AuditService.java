package com.autonomousenterprise.api.audit;

import com.autonomousenterprise.api.correlation.CorrelationIdFilter;
import com.autonomousenterprise.api.persistence.audit.AuditEvent;
import com.autonomousenterprise.api.persistence.audit.AuditEventRepository;
import com.autonomousenterprise.api.persistence.audit.AuditEventResource;
import com.autonomousenterprise.api.persistence.identity.Organization;
import com.autonomousenterprise.api.persistence.identity.OrganizationMembership;
import com.autonomousenterprise.api.persistence.identity.OrganizationMembershipRepository;
import com.autonomousenterprise.api.persistence.identity.OrganizationRepository;
import com.autonomousenterprise.api.security.OrganizationContext;
import java.time.Instant;
import java.util.UUID;
import org.slf4j.MDC;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

@Service
public class AuditService {

	private final AuditEventRepository auditEventRepository;
	private final OrganizationRepository organizationRepository;
	private final OrganizationMembershipRepository membershipRepository;
	private final AuditDenialRecorder denialRecorder;

	public AuditService(
			AuditEventRepository auditEventRepository,
			OrganizationRepository organizationRepository,
			OrganizationMembershipRepository membershipRepository,
			AuditDenialRecorder denialRecorder) {
		this.auditEventRepository = auditEventRepository;
		this.organizationRepository = organizationRepository;
		this.membershipRepository = membershipRepository;
		this.denialRecorder = denialRecorder;
	}

	@Transactional
	public void recordTenant(
			OrganizationContext context,
			String eventType,
			String outcome,
			String metadata,
			AuditEventResource resource) {
		Organization organization = organizationRepository.findById(context.organizationId())
				.orElseThrow(() -> new IllegalStateException("Audit organization is unavailable."));
		OrganizationMembership actor = membershipRepository
				.findByOrganization_OrganizationIdAndMembershipIdAndStatus(
						context.organizationId(),
						context.membershipId(),
						com.autonomousenterprise.api.persistence.identity.OrganizationMembershipStatus.ACTIVE)
				.filter(candidate -> candidate.getIdentityPrincipal().getIdentityPrincipalId()
								.equals(context.identityPrincipalId())
						&& candidate.getIdentityPrincipal().getStatus()
								== com.autonomousenterprise.api.persistence.identity.IdentityPrincipalStatus.ACTIVE
						&& candidate.getOrganization().getStatus()
								== com.autonomousenterprise.api.persistence.identity.OrganizationStatus.ACTIVE)
				.orElseThrow(() -> new IllegalStateException("Audit actor is no longer active."));
		auditEventRepository.save(event(
				organization, actor, eventType, outcome, metadata, resource, Instant.now()));
	}

	public void recordDenied(OrganizationContext context, String operation) {
		String correlationId = correlationId();
		if (TransactionSynchronizationManager.isActualTransactionActive()
				&& TransactionSynchronizationManager.isSynchronizationActive()) {
			TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
				@Override
				public void afterCompletion(int status) {
					denialRecorder.record(context, operation, correlationId);
				}
			});
			return;
		}
		denialRecorder.record(context, operation, correlationId);
	}

	@Transactional
	public void recordPlatformIdentityProvisioned(UUID identityPrincipalId, UUID externalIdentityId) {
		auditEventRepository.save(AuditEvent.forPlatformService(
				"oidc-identity",
				"identity.principal.provisioned",
				"success",
				correlationId(),
				"{\"provisioning\":\"first_verified_login\",\"externalIdentityId\":\""
						+ externalIdentityId + "\"}",
				identityPrincipalId,
				Instant.now()));
	}

	@Transactional
	public void recordPlatformIdentityAuthenticated(UUID identityPrincipalId) {
		auditEventRepository.save(AuditEvent.forPlatformIdentity(
				identityPrincipalId,
				"identity.authenticated",
				"success",
				correlationId(),
				"{\"authenticationFlow\":\"oidc\"}",
				identityPrincipalId,
				Instant.now()));
	}

	private AuditEvent event(
			Organization organization,
			OrganizationMembership actor,
			String eventType,
			String outcome,
			String metadata,
			AuditEventResource resource,
			Instant occurredAt) {
		return AuditEvent.forMembershipResource(
				organization,
				actor,
				eventType,
				outcome,
				correlationId(),
				metadata,
				resource.requestId(),
				resource.agentRunId(),
				resource.agentDefinitionId(),
				resource.configVersion(),
				resource.resourceIdentityPrincipalId(),
				resource.membershipRoleId(),
				resource.rolePermissionId(),
				resource.documentId(),
				resource.chunkId(),
				resource.documentRoleGrantId(),
				resource.documentUserGrantId(),
				resource.toolDefinitionId(),
				resource.policyVersion(),
				resource.approvalId(),
				resource.executionId(),
				resource.executionAttemptNumber(),
				occurredAt);
	}

	private String correlationId() {
		String value = MDC.get(CorrelationIdFilter.MDC_KEY);
		return value == null || value.isBlank() || value.length() > 128 ? UUID.randomUUID().toString() : value;
	}

}
