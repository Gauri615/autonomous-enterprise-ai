package com.autonomousenterprise.api.persistence.identity;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RolePermissionRepository extends JpaRepository<RolePermission, UUID> {

	@Query("""
			select distinct permission.permissionKey
			from MembershipRole membershipRole, RolePermission rolePermission
			join rolePermission.permission permission
			where membershipRole.organization.organizationId = :organizationId
				and membershipRole.membership.membershipId = :membershipId
				and membershipRole.membership.identityPrincipal.identityPrincipalId = :identityPrincipalId
				and membershipRole.status = :activeGrant
				and membershipRole.membership.status = :activeMembership
				and membershipRole.membership.identityPrincipal.status = :activePrincipal
				and membershipRole.organization.status = :activeOrganization
				and membershipRole.role.status = :activeRole
				and rolePermission.organization.organizationId = :organizationId
				and rolePermission.role.roleId = membershipRole.role.roleId
				and rolePermission.status = :activeGrant
				and rolePermission.role.status = :activeRole
				and permission.status = :activePermission
			""")
	List<String> findEffectivePermissionKeys(
			@Param("organizationId") UUID organizationId,
			@Param("membershipId") UUID membershipId,
			@Param("identityPrincipalId") UUID identityPrincipalId,
			@Param("activeGrant") GrantStatus activeGrant,
			@Param("activeMembership") OrganizationMembershipStatus activeMembership,
			@Param("activePrincipal") IdentityPrincipalStatus activePrincipal,
			@Param("activeOrganization") OrganizationStatus activeOrganization,
			@Param("activeRole") RoleStatus activeRole,
			@Param("activePermission") PermissionStatus activePermission);
}
