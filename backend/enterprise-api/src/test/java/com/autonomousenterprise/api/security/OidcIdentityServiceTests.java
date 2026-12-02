package com.autonomousenterprise.api.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.autonomousenterprise.api.persistence.identity.ExternalIdentityRepository;
import com.autonomousenterprise.api.persistence.identity.ExternalSubject;
import com.autonomousenterprise.api.persistence.identity.IdentityPrincipal;
import com.autonomousenterprise.api.persistence.identity.IdentityPrincipalRepository;
import com.autonomousenterprise.api.persistence.identity.IdentityPrincipalStatus;
import com.autonomousenterprise.api.persistence.identity.OidcIssuer;
import com.autonomousenterprise.api.persistence.identity.OrganizationMembershipRepository;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@ActiveProfiles("test")
@Sql(scripts = "/identity-schema-h2.sql")
@Transactional
class OidcIdentityServiceTests {

	private static final OidcIssuer ISSUER = new OidcIssuer("https://id.example/tenant");
	private static final ExternalSubject SUBJECT = new ExternalSubject("employee-123");

	@Autowired
	private OidcIdentityService oidcIdentityService;

	@Autowired
	private ExternalIdentityRepository externalIdentityRepository;

	@Autowired
	private IdentityPrincipalRepository identityPrincipalRepository;

	@Autowired
	private OrganizationMembershipRepository organizationMembershipRepository;

	@Test
	void firstLoginCreatesOnlyGlobalPrincipalAndExactExternalIdentityAndRepeatedLoginResolvesIt() {
		var principalId = oidcIdentityService.resolveOrProvision(ISSUER, SUBJECT);
		var subsequentPrincipalId = oidcIdentityService.resolveOrProvision(ISSUER, SUBJECT);

		assertThat(subsequentPrincipalId).isEqualTo(principalId);
		assertThat(identityPrincipalRepository.findById(principalId))
				.hasValueSatisfying(principal ->
						assertThat(principal.getStatus()).isEqualTo(IdentityPrincipalStatus.ACTIVE));
		assertThat(externalIdentityRepository.findByIssuerAndSubject(ISSUER, SUBJECT))
				.hasValueSatisfying(identity -> {
					assertThat(identity.isLinked()).isTrue();
					assertThat(identity.getIssuer()).isEqualTo(ISSUER);
					assertThat(identity.getSubject()).isEqualTo(SUBJECT);
				});
		assertThat(organizationMembershipRepository.count()).isZero();
	}

	@Test
	void issuerAndSubjectAreResolvedAsAnExactPair() {
		var original = oidcIdentityService.resolveOrProvision(ISSUER, SUBJECT);
		var caseVariant = oidcIdentityService.resolveOrProvision(ISSUER, new ExternalSubject("Employee-123"));
		var issuerVariant = oidcIdentityService.resolveOrProvision(
				new OidcIssuer("https://ID.example/tenant"), SUBJECT);

		assertThat(caseVariant).isNotEqualTo(original);
		assertThat(issuerVariant).isNotEqualTo(original);
		assertThat(identityPrincipalRepository.count()).isEqualTo(3);
	}

	@Test
	void disabledPrincipalCannotAuthenticateThroughItsExternalIdentity() {
		IdentityPrincipal principal = identityPrincipalRepository.saveAndFlush(new IdentityPrincipal());
		principal.transitionTo(IdentityPrincipalStatus.DISABLED, Instant.now());
		identityPrincipalRepository.saveAndFlush(principal);
		Instant verifiedAt = Instant.now();
		externalIdentityRepository.saveAndFlush(new com.autonomousenterprise.api.persistence.identity.ExternalIdentity(
				principal, ISSUER, SUBJECT, verifiedAt, verifiedAt));

		assertThatThrownBy(() -> oidcIdentityService.resolveOrProvision(ISSUER, SUBJECT))
				.isInstanceOf(OidcIdentityRejectedException.class);
	}

	@Test
	void unlinkedExternalIdentityIsNotSilentlyRelinkedDuringLogin() {
		IdentityPrincipal principal = identityPrincipalRepository.saveAndFlush(new IdentityPrincipal());
		Instant verifiedAt = Instant.now();
		var externalIdentity = externalIdentityRepository.saveAndFlush(
				new com.autonomousenterprise.api.persistence.identity.ExternalIdentity(
						principal, ISSUER, SUBJECT, verifiedAt, verifiedAt));
		externalIdentity.unlink(verifiedAt.plusSeconds(1));
		externalIdentityRepository.saveAndFlush(externalIdentity);

		assertThatThrownBy(() -> oidcIdentityService.resolveOrProvision(ISSUER, SUBJECT))
				.isInstanceOf(OidcIdentityRejectedException.class);
	}
}
