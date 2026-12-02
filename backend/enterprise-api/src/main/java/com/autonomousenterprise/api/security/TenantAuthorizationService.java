package com.autonomousenterprise.api.security;

import com.autonomousenterprise.api.audit.AuditService;
import com.autonomousenterprise.api.persistence.identity.GrantStatus;
import com.autonomousenterprise.api.persistence.identity.IdentityPrincipalStatus;
import com.autonomousenterprise.api.persistence.identity.OrganizationMembershipStatus;
import com.autonomousenterprise.api.persistence.identity.OrganizationStatus;
import com.autonomousenterprise.api.persistence.identity.PermissionStatus;
import com.autonomousenterprise.api.persistence.identity.RolePermissionRepository;
import com.autonomousenterprise.api.persistence.identity.RoleStatus;
import java.util.List;
import java.util.Objects;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TenantAuthorizationService {

	private final OrganizationContextService organizationContextService;
	private final RolePermissionRepository rolePermissionRepository;
	private final AuditService auditService;

	public TenantAuthorizationService(
			OrganizationContextService organizationContextService,
			RolePermissionRepository rolePermissionRepository,
			AuditService auditService) {
		this.organizationContextService = organizationContextService;
		this.rolePermissionRepository = rolePermissionRepository;
		this.auditService = auditService;
	}

	@Transactional(readOnly = true)
	public void requirePermission(OrganizationContext suppliedContext, String permissionKey) {
		try {
			if (hasPermission(suppliedContext, permissionKey)) {
				return;
			}
		}
		catch (OrganizationAccessDeniedException exception) {
			auditService.recordDenied(suppliedContext, permissionKey);
			throw exception;
		}
		auditService.recordDenied(suppliedContext, permissionKey);
		throw new OrganizationAccessDeniedException();
	}

	@Transactional(readOnly = true)
	public boolean hasPermission(OrganizationContext suppliedContext, String permissionKey) {
		Objects.requireNonNull(suppliedContext, "Organization context is required.");
		if (permissionKey == null || permissionKey.isBlank()) {
			throw new IllegalArgumentException("Permission key is required.");
		}

		OrganizationContext current = organizationContextService.resolveSelectedMembership(
				suppliedContext.identityPrincipalId(), suppliedContext.membershipId());
		if (!current.organizationId().equals(suppliedContext.organizationId())) {
			throw new OrganizationAccessDeniedException();
		}

		return rolePermissionRepository.findEffectivePermissionKeys(
						current.organizationId(),
						current.membershipId(),
						current.identityPrincipalId(),
						GrantStatus.ACTIVE,
						OrganizationMembershipStatus.ACTIVE,
						IdentityPrincipalStatus.ACTIVE,
						OrganizationStatus.ACTIVE,
						RoleStatus.ACTIVE,
						PermissionStatus.ACTIVE)
				.contains(permissionKey);
	}

	@Transactional(readOnly = true)
	public List<String> effectivePermissionKeys(OrganizationContext suppliedContext) {
		Objects.requireNonNull(suppliedContext, "Organization context is required.");
		OrganizationContext current = organizationContextService.resolveSelectedMembership(
				suppliedContext.identityPrincipalId(), suppliedContext.membershipId());
		if (!current.organizationId().equals(suppliedContext.organizationId())) {
			throw new OrganizationAccessDeniedException();
		}
		return rolePermissionRepository.findEffectivePermissionKeys(
						current.organizationId(),
						current.membershipId(),
						current.identityPrincipalId(),
						GrantStatus.ACTIVE,
						OrganizationMembershipStatus.ACTIVE,
						IdentityPrincipalStatus.ACTIVE,
						OrganizationStatus.ACTIVE,
						RoleStatus.ACTIVE,
						PermissionStatus.ACTIVE))
				.stream()
				.toList();
	}
}
