package com.autonomousenterprise.api.audit;

import com.autonomousenterprise.api.persistence.audit.AuditEvent;
import com.autonomousenterprise.api.persistence.audit.AuditEventRepository;
import com.autonomousenterprise.api.persistence.support.SupportRequestCursorCodec;
import com.autonomousenterprise.api.security.OrganizationContext;
import com.autonomousenterprise.api.security.TenantAuthorizationService;
import com.autonomousenterprise.api.support.SupportRequestPage;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class AuditReadService {

	private final AuditEventRepository auditEventRepository;
	private final TenantAuthorizationService authorizationService;
	private final SupportRequestCursorCodec cursorCodec;

	public AuditReadService(
			AuditEventRepository auditEventRepository,
			TenantAuthorizationService authorizationService,
			SupportRequestCursorCodec cursorCodec) {
		this.auditEventRepository = auditEventRepository;
		this.authorizationService = authorizationService;
		this.cursorCodec = cursorCodec;
	}

	@Transactional(readOnly = true)
	public SupportRequestPage<AuditEvent> list(OrganizationContext context, int limit, String cursor) {
		authorizationService.requirePermission(context, "audit:read");
		if (limit < 1 || limit > 100) {
			throw new IllegalArgumentException("Audit page size must be between 1 and 100.");
		}
		SupportRequestCursorCodec.Position position =
				cursorCodec.decode(cursor, context, "audit-events", null, "all");
		List<AuditEvent> rows = auditEventRepository.findPage(
				context.organizationId(),
				position == null ? null : position.createdAt(),
				position == null ? null : position.recordId(),
				PageRequest.of(0, limit + 1));
		boolean hasMore = rows.size() > limit;
		List<AuditEvent> visibleRows = hasMore ? rows.subList(0, limit) : rows;
		String nextCursor = hasMore
				? cursorCodec.encode(
						context,
						"audit-events",
						null,
						"all",
						visibleRows.get(visibleRows.size() - 1).getOccurredAt(),
						visibleRows.get(visibleRows.size() - 1).getAuditEventId())
				: null;
		return new SupportRequestPage<>(visibleRows, nextCursor);
	}

	@Transactional(readOnly = true)
	public AuditEvent get(OrganizationContext context, UUID eventId) {
		authorizationService.requirePermission(context, "audit:read");
		return auditEventRepository
				.findByOrganization_OrganizationIdAndAuditEventId(context.organizationId(), eventId)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
	}
}
