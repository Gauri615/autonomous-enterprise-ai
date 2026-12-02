package com.autonomousenterprise.api.security;

import com.autonomousenterprise.api.audit.AuditService;
import com.autonomousenterprise.api.persistence.identity.ExternalIdentity;
import com.autonomousenterprise.api.persistence.identity.ExternalIdentityRepository;
import com.autonomousenterprise.api.persistence.identity.ExternalSubject;
import com.autonomousenterprise.api.persistence.identity.IdentityPrincipal;
import com.autonomousenterprise.api.persistence.identity.IdentityPrincipalRepository;
import com.autonomousenterprise.api.persistence.identity.IdentityPrincipalStatus;
import com.autonomousenterprise.api.persistence.identity.OidcIssuer;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class OidcIdentityService {

	private final ExternalIdentityRepository externalIdentityRepository;
	private final IdentityPrincipalRepository identityPrincipalRepository;
	private final AuditService auditService;
	private final TransactionTemplate transactionTemplate;

	public OidcIdentityService(
			ExternalIdentityRepository externalIdentityRepository,
			IdentityPrincipalRepository identityPrincipalRepository,
			AuditService auditService,
			PlatformTransactionManager transactionManager) {
		this.externalIdentityRepository = externalIdentityRepository;
		this.identityPrincipalRepository = identityPrincipalRepository;
		this.auditService = auditService;
		this.transactionTemplate = new TransactionTemplate(transactionManager);
	}

	public UUID resolveOrProvision(OidcIssuer issuer, ExternalSubject subject) {
		Objects.requireNonNull(issuer, "OIDC issuer is required.");
		Objects.requireNonNull(subject, "OIDC subject is required.");

		UUID identityPrincipalId;
		try {
			identityPrincipalId = requireTransactionResult(transactionTemplate.execute(status ->
					resolveOrProvisionInTransaction(issuer, subject)));
		}
		catch (DataIntegrityViolationException conflict) {
			identityPrincipalId = requireTransactionResult(transactionTemplate.execute(status ->
					externalIdentityRepository.findByIssuerAndSubject(issuer, subject)
							.map(this::requireEligibleIdentity)
							.orElseThrow(() -> conflict)));
		}
		auditService.recordPlatformIdentityAuthenticated(identityPrincipalId);
		return identityPrincipalId;
	}

	private UUID resolveOrProvisionInTransaction(OidcIssuer issuer, ExternalSubject subject) {
		return externalIdentityRepository.findByIssuerAndSubject(issuer, subject)
				.map(this::requireEligibleIdentity)
				.orElseGet(() -> provision(issuer, subject));
	}

	private UUID provision(OidcIssuer issuer, ExternalSubject subject) {
		IdentityPrincipal principal = identityPrincipalRepository.save(new IdentityPrincipal());
		Instant verifiedAt = Instant.now();
		ExternalIdentity externalIdentity = new ExternalIdentity(
				principal, issuer, subject, verifiedAt, verifiedAt);
		externalIdentityRepository.saveAndFlush(externalIdentity);
		auditService.recordPlatformIdentityProvisioned(
				principal.getIdentityPrincipalId(), externalIdentity.getExternalIdentityId());
		return principal.getIdentityPrincipalId();
	}

	private UUID requireEligibleIdentity(ExternalIdentity externalIdentity) {
		IdentityPrincipal principal = externalIdentity.getIdentityPrincipal();
		if (!externalIdentity.isLinked() || principal.getStatus() != IdentityPrincipalStatus.ACTIVE) {
			throw new OidcIdentityRejectedException();
		}
		return principal.getIdentityPrincipalId();
	}

	private static UUID requireTransactionResult(UUID result) {
		return Objects.requireNonNull(result, "Identity resolution returned no principal.");
	}
}
