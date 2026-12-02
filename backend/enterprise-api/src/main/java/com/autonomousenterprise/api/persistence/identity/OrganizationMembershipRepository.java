package com.autonomousenterprise.api.persistence.identity;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import com.autonomousenterprise.api.persistence.identity.IdentityPrincipalStatus;
import com.autonomousenterprise.api.persistence.identity.OrganizationStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface OrganizationMembershipRepository extends JpaRepository<OrganizationMembership, UUID> {

	List<OrganizationMembership> findAllByOrganization_OrganizationIdAndIdentityPrincipal_IdentityPrincipalId(
			UUID organizationId,
			UUID identityPrincipalId);

	List<OrganizationMembership> findAllByIdentityPrincipal_IdentityPrincipalId(UUID identityPrincipalId);

	Optional<OrganizationMembership> findByMembershipIdAndIdentityPrincipal_IdentityPrincipalId(
			UUID membershipId,
			UUID identityPrincipalId);

	Optional<OrganizationMembership> findByOrganization_OrganizationIdAndMembershipIdAndStatus(
			UUID organizationId,
			UUID membershipId,
			OrganizationMembershipStatus status);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("""
			select membership
			from OrganizationMembership membership
			where membership.organization.organizationId = :organizationId
				and membership.membershipId = :membershipId
				and membership.status = :status
			""")
	Optional<OrganizationMembership> findForUpdate(
			@Param("organizationId") UUID organizationId,
			@Param("membershipId") UUID membershipId,
			@Param("status") OrganizationMembershipStatus status);

	@Query("""
			select membership
			from OrganizationMembership membership
			where membership.organization.organizationId = :organizationId
				and membership.organization.status = :organizationStatus
				and membership.status = :membershipStatus
				and membership.identityPrincipal.status = :principalStatus
				and (
					:cursorAt is null
					or membership.createdAt < :cursorAt
					or (membership.createdAt = :cursorAt and membership.membershipId < :cursorId)
				)
			order by membership.createdAt desc, membership.membershipId desc
			""")
	List<OrganizationMembership> findActiveDirectoryPage(
			@Param("organizationId") UUID organizationId,
			@Param("organizationStatus") OrganizationStatus organizationStatus,
			@Param("membershipStatus") OrganizationMembershipStatus membershipStatus,
			@Param("principalStatus") IdentityPrincipalStatus principalStatus,
			@Param("cursorAt") java.time.Instant cursorAt,
			@Param("cursorId") UUID cursorId,
			Pageable pageable);
}
