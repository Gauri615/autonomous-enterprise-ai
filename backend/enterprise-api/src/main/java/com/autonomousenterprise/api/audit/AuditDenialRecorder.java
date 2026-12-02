package com.autonomousenterprise.api.audit;

import com.autonomousenterprise.api.persistence.audit.AuditEvent;
import com.autonomousenterprise.api.persistence.audit.AuditEventRepository;
import com.autonomousenterprise.api.persistence.identity.OrganizationMembership;
import com.autonomousenterprise.api.persistence.identity.OrganizationMembershipRepository;
import com.autonomousenterprise.api.persistence.identity.OrganizationRepository;
import com.autonomousenterprise.api.security.OrganizationContext;
import java.time.Instant;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuditDenialRecorder {

	private final AuditEventRepository auditEventRepository;
	private final OrganizationRepository organizationRepository;
	private final OrganizationMembershipRepository membershipRepository;

	public AuditDenialRecorder(
			AuditEventRepository auditEventRepository,
			OrganizationRepository organizationRepository,
			OrganizationMembershipRepository membershipRepository) {
		this.auditEventRepository = auditEventRepository;
		this.organizationRepository = organizationRepository;
		this.membershipRepository = membershipRepository;
	}

	@Transactional(propagation = Propagation.REQUIRES_NEW)
	public void record(OrganizationContext context, String operation, String correlationId) {
		var organization = organizationRepository.findById(context.organizationId()).orElse(null);
		OrganizationMembership actor = membershipRepository.findById(context.membershipId())
				.filter(candidate -> candidate.getOrganization().getOrganizationId()
						.equals(context.organizationId()))
				.orElse(null);
		if (organization == null || actor == null) {
			return;
		}
		auditEventRepository.save(AuditEvent.forMembership(
				organization,
				actor,
				"authorization.denied",
				"denied",
				correlationId,
				"{\"operation\":\"" + safeCode(operation) + "\"}",
				null,
				null,
				null,
				null,
				Instant.now()));
	}

	private String safeCode(String value) {
		if (value == null || !value.matches("[A-Za-z0-9._:-]{1,128}")) {
			return "unspecified";
		}
		return value;
	}
}
