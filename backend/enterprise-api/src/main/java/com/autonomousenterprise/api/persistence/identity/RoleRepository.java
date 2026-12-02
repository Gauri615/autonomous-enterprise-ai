package com.autonomousenterprise.api.persistence.identity;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RoleRepository extends JpaRepository<Role, UUID> {

	List<Role> findAllByOrganization_OrganizationId(UUID organizationId);

	Optional<Role> findByOrganization_OrganizationIdAndRoleKey(UUID organizationId, String roleKey);

	Optional<Role> findByOrganization_OrganizationIdAndRoleIdAndStatus(
			UUID organizationId, UUID roleId, RoleStatus status);
}
