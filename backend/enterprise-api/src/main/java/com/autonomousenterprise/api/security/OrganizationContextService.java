package com.autonomousenterprise.api.security;

import com.autonomousenterprise.api.persistence.identity.IdentityPrincipal;
import com.autonomousenterprise.api.persistence.identity.IdentityPrincipalRepository;
import com.autonomousenterprise.api.persistence.identity.IdentityPrincipalStatus;
import com.autonomousenterprise.api.persistence.identity.OrganizationMembership;
import com.autonomousenterprise.api.persistence.identity.OrganizationMembershipRepository;
import com.autonomousenterprise.api.persistence.identity.OrganizationMembershipStatus;
import com.autonomousenterprise.api.persistence.identity.OrganizationStatus;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OrganizationContextService {

	private final IdentityPrincipalRepository identityPrincipalRepository;
	private final OrganizationMembershipRepository organizationMembershipRepository;

	public OrganizationContextService(
			IdentityPrincipalRepository identityPrincipalRepository,
			OrganizationMembershipRepository organizationMembershipRepository) {
		this.identityPrincipalRepository = identityPrincipalRepository;
		this.organizationMembershipRepository = organizationMembershipRepository;
	}

	@Transactional(readOnly = true)
	public List<OrganizationMembershipOption> listActiveMemberships(UUID identityPrincipalId) {
		requireActivePrincipal(identityPrincipalId);
		return organizationMembershipRepository
				.findAllByIdentityPrincipal_IdentityPrincipalId(identityPrincipalId)
				.stream()
				.filter(this::isEligible)
				.sorted(Comparator.comparing(membership -> membership.getOrganization().getDisplayName()))
				.map(membership -> new OrganizationMembershipOption(
						membership.getMembershipId(),
						membership.getOrganization().getOrganizationId(),
						membership.getOrganization().getDisplayName()))
				.toList();
	}

	@Transactional(readOnly = true)
	public OrganizationContext selectMembership(UUID identityPrincipalId, UUID membershipId) {
		IdentityPrincipal principal = requireActivePrincipal(identityPrincipalId);
		OrganizationMembership membership = findOwnedMembership(identityPrincipalId, membershipId);
		return requireEligible(principal, membership);
	}

	@Transactional(readOnly = true)
	public OrganizationContext resolveSelectedMembership(UUID identityPrincipalId, UUID membershipId) {
		IdentityPrincipal principal = requireActivePrincipal(identityPrincipalId);
		OrganizationMembership membership = findOwnedMembership(identityPrincipalId, membershipId);
		return requireEligible(principal, membership);
	}

	private IdentityPrincipal requireActivePrincipal(UUID identityPrincipalId) {
		IdentityPrincipal principal = identityPrincipalRepository.findById(identityPrincipalId)
				.orElseThrow(OrganizationAccessDeniedException::new);
		if (principal.getStatus() != IdentityPrincipalStatus.ACTIVE) {
			throw new OrganizationAccessDeniedException();
		}
		return principal;
	}

	private OrganizationMembership findOwnedMembership(UUID identityPrincipalId, UUID membershipId) {
		return organizationMembershipRepository
				.findByMembershipIdAndIdentityPrincipal_IdentityPrincipalId(membershipId, identityPrincipalId)
				.orElseThrow(OrganizationMembershipNotFoundException::new);
	}

	private OrganizationContext requireEligible(IdentityPrincipal principal, OrganizationMembership membership) {
		if (!isEligible(membership)
				|| !principal.getIdentityPrincipalId().equals(
						membership.getIdentityPrincipal().getIdentityPrincipalId())) {
			throw new OrganizationAccessDeniedException();
		}
		return new OrganizationContext(
				principal.getIdentityPrincipalId(),
				membership.getOrganization().getOrganizationId(),
				membership.getMembershipId(),
				membership.getOrganization().getDisplayName());
	}

	private boolean isEligible(OrganizationMembership membership) {
		return membership.getStatus() == OrganizationMembershipStatus.ACTIVE
				&& membership.getOrganization().getStatus() == OrganizationStatus.ACTIVE;
	}

	public record OrganizationMembershipOption(UUID membershipId, UUID organizationId, String organizationName) {
	}
}
