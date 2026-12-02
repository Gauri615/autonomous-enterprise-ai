package com.autonomousenterprise.api.persistence.identity;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MembershipRoleRepository extends JpaRepository<MembershipRole, UUID> {

	List<MembershipRole> findAllByOrganization_OrganizationIdAndMembership_MembershipIdAndStatus(
			UUID organizationId,
			UUID membershipId,
			GrantStatus status);
}
