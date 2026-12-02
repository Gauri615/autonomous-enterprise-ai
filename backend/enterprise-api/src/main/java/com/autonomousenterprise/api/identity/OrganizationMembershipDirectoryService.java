package com.autonomousenterprise.api.identity;

import com.autonomousenterprise.api.audit.AuditService;
import com.autonomousenterprise.api.persistence.audit.AuditEventResource;
import com.autonomousenterprise.api.persistence.identity.IdentityPrincipalStatus;
import com.autonomousenterprise.api.persistence.identity.OrganizationMembership;
import com.autonomousenterprise.api.persistence.identity.OrganizationMembershipRepository;
import com.autonomousenterprise.api.persistence.identity.OrganizationMembershipStatus;
import com.autonomousenterprise.api.persistence.identity.OrganizationStatus;
import com.autonomousenterprise.api.persistence.support.SupportRequestCursorCodec;
import com.autonomousenterprise.api.security.OrganizationContext;
import com.autonomousenterprise.api.security.TenantAuthorizationService;
import com.autonomousenterprise.api.support.SupportRequestPage;
import com.autonomousenterprise.api.support.SupportRequestPermissions;
import java.util.List;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

@Service
public class OrganizationMembershipDirectoryService {

	private static final int MAX_PAGE_SIZE = 100;
	private static final String COLLECTION = "organization-memberships";

	private final TenantAuthorizationService authorizationService;
	private final OrganizationMembershipRepository membershipRepository;
	private final SupportRequestCursorCodec cursorCodec;
	private final AuditService auditService;

	public OrganizationMembershipDirectoryService(
			TenantAuthorizationService authorizationService,
			OrganizationMembershipRepository membershipRepository,
			SupportRequestCursorCodec cursorCodec,
			AuditService auditService) {
		this.authorizationService = authorizationService;
		this.membershipRepository = membershipRepository;
		this.cursorCodec = cursorCodec;
		this.auditService = auditService;
	}

	@Transactional
	public SupportRequestPage<OrganizationMembershipDirectoryEntry> list(
			OrganizationContext context, int limit, String cursor) {
		if (limit < 1 || limit > MAX_PAGE_SIZE) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Page limit is out of range.");
		}
		authorizationService.requirePermission(context, SupportRequestPermissions.READ_ORGANIZATION);
		authorizationService.requirePermission(context, SupportRequestPermissions.ASSIGN);

		var position = cursorCodec.decode(cursor, context, COLLECTION, null, "active");
		List<OrganizationMembership> rows = membershipRepository.findActiveDirectoryPage(
				context.organizationId(),
				OrganizationStatus.ACTIVE,
				OrganizationMembershipStatus.ACTIVE,
				IdentityPrincipalStatus.ACTIVE,
				position == null ? null : position.createdAt(),
				position == null ? null : position.recordId(),
				PageRequest.of(0, limit + 1));
		boolean hasMore = rows.size() > limit;
		List<OrganizationMembership> visibleRows = hasMore ? rows.subList(0, limit) : rows;
		String nextCursor = hasMore
				? cursorCodec.encode(
						context,
						COLLECTION,
						null,
						"active",
						visibleRows.get(visibleRows.size() - 1).getCreatedAt(),
						visibleRows.get(visibleRows.size() - 1).getMembershipId())
				: null;
		auditService.recordTenant(
				context,
				"organization.membership.directory_listed",
				"success",
				"{\"resultCount\":" + visibleRows.size() + "}",
				AuditEventResource.none());
		return new SupportRequestPage<>(
				visibleRows.stream()
						.map(membership -> new OrganizationMembershipDirectoryEntry(
								membership.getMembershipId(),
								membership.getStatus().name(),
								membership.getActivatedAt()))
						.toList(),
				nextCursor);
	}
}
