package com.autonomousenterprise.api.support;

import com.autonomousenterprise.api.audit.AuditService;
import com.autonomousenterprise.api.persistence.audit.AuditEventResource;
import com.autonomousenterprise.api.persistence.identity.IdentityPrincipalStatus;
import com.autonomousenterprise.api.persistence.identity.OrganizationMembership;
import com.autonomousenterprise.api.persistence.identity.OrganizationMembershipRepository;
import com.autonomousenterprise.api.persistence.identity.OrganizationMembershipStatus;
import com.autonomousenterprise.api.persistence.identity.OrganizationStatus;
import com.autonomousenterprise.api.persistence.support.InvalidSupportRequestRequestException;
import com.autonomousenterprise.api.persistence.support.RequestMessage;
import com.autonomousenterprise.api.persistence.support.RequestMessageAuthorKind;
import com.autonomousenterprise.api.persistence.support.RequestMessageKind;
import com.autonomousenterprise.api.persistence.support.RequestMessageRepository;
import com.autonomousenterprise.api.persistence.support.SupportRequest;
import com.autonomousenterprise.api.persistence.support.SupportRequestConflictException;
import com.autonomousenterprise.api.persistence.support.SupportRequestCursorCodec;
import com.autonomousenterprise.api.persistence.support.SupportRequestNotFoundException;
import com.autonomousenterprise.api.persistence.support.SupportRequestRepository;
import com.autonomousenterprise.api.persistence.support.SupportRequestStatus;
import com.autonomousenterprise.api.persistence.support.SupportRequestTransitionException;
import com.autonomousenterprise.api.security.OrganizationAccessDeniedException;
import com.autonomousenterprise.api.security.OrganizationContext;
import com.autonomousenterprise.api.security.TenantAuthorizationService;
import com.autonomousenterprise.api.support.api.CreateRequestMessageRequest;
import com.autonomousenterprise.api.support.api.CreateSupportRequestRequest;
import com.autonomousenterprise.api.support.api.RequestMessageResponse;
import com.autonomousenterprise.api.support.api.SupportRequestDetail;
import com.autonomousenterprise.api.support.api.SupportRequestSummary;
import com.autonomousenterprise.api.support.api.UpdateSupportRequestRequest;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SupportRequestService {

	private static final int MAX_PAGE_SIZE = 100;

	private final SupportRequestRepository supportRequestRepository;
	private final RequestMessageRepository requestMessageRepository;
	private final OrganizationMembershipRepository organizationMembershipRepository;
	private final TenantAuthorizationService tenantAuthorizationService;
	private final SupportRequestCursorCodec cursorCodec;
	private final IdempotencyKeySupport idempotencyKeySupport;
	private final AuditService auditService;

	public SupportRequestService(
			SupportRequestRepository supportRequestRepository,
			RequestMessageRepository requestMessageRepository,
			OrganizationMembershipRepository organizationMembershipRepository,
			TenantAuthorizationService tenantAuthorizationService,
			SupportRequestCursorCodec cursorCodec,
			IdempotencyKeySupport idempotencyKeySupport,
			AuditService auditService) {
		this.supportRequestRepository = supportRequestRepository;
		this.requestMessageRepository = requestMessageRepository;
		this.organizationMembershipRepository = organizationMembershipRepository;
		this.tenantAuthorizationService = tenantAuthorizationService;
		this.cursorCodec = cursorCodec;
		this.idempotencyKeySupport = idempotencyKeySupport;
		this.auditService = auditService;
	}

	@Transactional
	public SupportRequestDetail create(
			OrganizationContext context,
			CreateSupportRequestRequest request,
			String idempotencyKey) {
		tenantAuthorizationService.requirePermission(context, SupportRequestPermissions.CREATE);
		OrganizationMembership actor = requireCurrentMembership(context);
		byte[] keyHash = idempotencyKeySupport.hashKey(idempotencyKey);
		byte[] fingerprint = idempotencyKeySupport.fingerprint(request.title(), request.description());
		var existing = supportRequestRepository
				.findByOrganization_OrganizationIdAndRequesterMembership_MembershipIdAndIdempotencyKeyHash(
						context.organizationId(), context.membershipId(), keyHash);
		if (existing.isPresent()) {
			SupportRequest prior = existing.get();
			if (!idempotencyKeySupport.matches(prior.getRequestFingerprint(), fingerprint)) {
				throw new SupportRequestConflictException();
			}
			return toDetail(prior);
		}

		SupportRequest supportRequest = new SupportRequest(
				actor.getOrganization(), actor, request.title(), request.description(), keyHash, fingerprint);
		try {
			supportRequestRepository.saveAndFlush(supportRequest);
		}
		catch (DataIntegrityViolationException exception) {
			if (isConstraintViolation(exception, "uq_support_request_idempotency")) {
				throw new SupportRequestConflictException();
			}
			throw exception;
		}
		auditService.recordTenant(
				context, "support.request.created", "success", "{\"status\":\"OPEN\"}",
				AuditEventResource.request(supportRequest.getRequestId()));
		return toDetail(supportRequest);
	}

	@Transactional
	public SupportRequestPage<SupportRequestSummary> list(
			OrganizationContext context, int limit, String cursor, String statusValue) {
		checkPageSize(limit);
		SupportRequestStatus status = parseStatus(statusValue);
		boolean organizationWide = tenantAuthorizationService.hasPermission(
				context, SupportRequestPermissions.READ_ORGANIZATION);
		UUID requesterMembershipId = null;
		String scope = "organization";
		if (!organizationWide) {
			tenantAuthorizationService.requirePermission(context, SupportRequestPermissions.READ_OWN);
			requesterMembershipId = context.membershipId();
			scope = "own";
		}
		String filter = scope + ":" + (status == null ? "*" : status.apiValue());
		SupportRequestCursorCodec.Position position =
				cursorCodec.decode(cursor, context, "support-requests", null, filter);
		List<SupportRequest> rows = supportRequestRepository.findPage(
				context.organizationId(),
				requesterMembershipId,
				status,
				position == null ? null : position.createdAt(),
				position == null ? null : position.recordId(),
				PageRequest.of(0, limit + 1));
		boolean hasMore = rows.size() > limit;
		List<SupportRequest> visibleRows = hasMore ? rows.subList(0, limit) : rows;
		String nextCursor = hasMore
				? cursorCodec.encode(
						context,
						"support-requests",
						null,
						filter,
						visibleRows.get(visibleRows.size() - 1).getCreatedAt(),
						visibleRows.get(visibleRows.size() - 1).getRequestId())
				: null;
		auditService.recordTenant(
				context,
				"support.request.listed",
				"success",
				"{\"resultCount\":" + visibleRows.size() + "}",
				AuditEventResource.none());
		return new SupportRequestPage<>(visibleRows.stream().map(this::toSummary).toList(), nextCursor);
	}

	@Transactional
	public SupportRequestDetail get(OrganizationContext context, UUID requestId) {
		SupportRequest request = requireRequestAccess(context, requestId).request();
		auditService.recordTenant(
				context, "support.request.read", "success", null, AuditEventResource.request(requestId));
		return toDetail(request);
	}

	@Transactional
	public SupportRequestDetail updateStatus(
			OrganizationContext context, UUID requestId, UpdateSupportRequestRequest update) {
		RequestAccess access = requireRequestAccess(context, requestId);
		tenantAuthorizationService.requirePermission(context, SupportRequestPermissions.UPDATE);
		SupportRequest request = access.request();
		SupportRequestStatus target = parseRequiredStatus(update.outcomeStatus());
		boolean owner = isOwner(context, request);

		if (target == SupportRequestStatus.ESCALATED) {
			if (!owner) {
				throw new OrganizationAccessDeniedException();
			}
			requireOwnRead(context, access);
			tenantAuthorizationService.requirePermission(context, SupportRequestPermissions.CREATE_MESSAGES);
			if (update.reason() == null || update.reason().isBlank()) {
				throw new InvalidSupportRequestRequestException();
			}
		}
		else if (target == SupportRequestStatus.IN_PROGRESS) {
			requireOrganizationRead(context, access);
			if (update.reason() != null && !update.reason().isBlank()) {
				throw new InvalidSupportRequestRequestException();
			}
		}
		else if (target == SupportRequestStatus.ANSWERED) {
			requireOrganizationRead(context, access);
			if (update.reason() != null && !update.reason().isBlank()) {
				throw new InvalidSupportRequestRequestException();
			}
			if (!requestMessageRepository
					.existsByOrganization_OrganizationIdAndSupportRequest_RequestIdAndMessageKind(
							context.organizationId(), requestId, RequestMessageKind.RESPONSE)) {
				throw new SupportRequestConflictException();
			}
		}
		else {
			throw new InvalidSupportRequestRequestException();
		}

		try {
			request.transitionTo(target, Instant.now());
		}
		catch (SupportRequestTransitionException exception) {
			throw new SupportRequestConflictException();
		}

		if (target == SupportRequestStatus.ESCALATED) {
			OrganizationMembership actor = requireCurrentMembership(context);
			requestMessageRepository.save(new RequestMessage(
					request.getOrganization(),
					request,
					actor,
					RequestMessageAuthorKind.MEMBERSHIP,
					RequestMessageKind.CLARIFICATION,
					update.reason(),
					Instant.now(),
					null,
					null));
		}
		auditService.recordTenant(
				context,
				"support.request.status.changed",
				"success",
				"{\"status\":\"" + target.name() + "\"}",
				AuditEventResource.request(requestId));
		return toDetail(request);
	}

	@Transactional
	public SupportRequestDetail assign(
			OrganizationContext context, UUID requestId, UUID assignedToMembershipId) {
		RequestAccess access = requireRequestAccess(context, requestId);
		requireOrganizationRead(context, access);
		tenantAuthorizationService.requirePermission(context, SupportRequestPermissions.ASSIGN);

		OrganizationMembership assignee = assignedToMembershipId == null
				? null
				: organizationMembershipRepository
						.findByOrganization_OrganizationIdAndMembershipIdAndStatus(
								context.organizationId(),
								assignedToMembershipId,
								OrganizationMembershipStatus.ACTIVE)
						.orElseThrow(SupportRequestNotFoundException::new);
		if (assignee != null
				&& (assignee.getIdentityPrincipal().getStatus() != IdentityPrincipalStatus.ACTIVE
						|| assignee.getOrganization().getStatus() != OrganizationStatus.ACTIVE)) {
			throw new SupportRequestNotFoundException();
		}
		try {
			access.request().assignTo(assignee);
		}
		catch (SupportRequestTransitionException exception) {
			throw new SupportRequestConflictException();
		}
		auditService.recordTenant(
				context, "support.request.assigned", "success", null, AuditEventResource.request(requestId));
		return toDetail(access.request());
	}

	@Transactional
	public SupportRequestDetail close(OrganizationContext context, UUID requestId) {
		RequestAccess access = requireRequestAccess(context, requestId);
		tenantAuthorizationService.requirePermission(context, SupportRequestPermissions.CLOSE);
		try {
			access.request().transitionTo(SupportRequestStatus.CLOSED, Instant.now());
		}
		catch (SupportRequestTransitionException exception) {
			throw new SupportRequestConflictException();
		}
		auditService.recordTenant(
				context, "support.request.closed", "success", null, AuditEventResource.request(requestId));
		return toDetail(access.request());
	}

	@Transactional
	public SupportRequestPage<RequestMessageResponse> listMessages(
			OrganizationContext context,
			UUID requestId,
			int limit,
			String cursor,
			String messageKindValue) {
		checkPageSize(limit);
		RequestAccess access = requireRequestAccess(context, requestId);
		tenantAuthorizationService.requirePermission(context, SupportRequestPermissions.READ_MESSAGES);
		RequestMessageKind messageKind = parseMessageKind(messageKindValue);
		if (messageKind == RequestMessageKind.INTERNAL_NOTE && !access.organizationWide()) {
			throw new SupportRequestNotFoundException();
		}
		String visibility = access.organizationWide() ? "organization" : "own";
		String filter = visibility + ":" + (messageKind == null ? "*" : messageKind.apiValue());
		SupportRequestCursorCodec.Position position =
				cursorCodec.decode(cursor, context, "request-messages", requestId, filter);
		List<RequestMessage> rows = requestMessageRepository.findPage(
				context.organizationId(),
				requestId,
				messageKind,
				access.organizationWide(),
				RequestMessageKind.INTERNAL_NOTE,
				position == null ? null : position.createdAt(),
				position == null ? null : position.recordId(),
				PageRequest.of(0, limit + 1));
		boolean hasMore = rows.size() > limit;
		List<RequestMessage> visibleRows = hasMore ? rows.subList(0, limit) : rows;
		String nextCursor = hasMore
				? cursorCodec.encode(
						context,
						"request-messages",
						requestId,
						filter,
						visibleRows.get(visibleRows.size() - 1).getCreatedAt(),
						visibleRows.get(visibleRows.size() - 1).getMessageId())
				: null;
		auditService.recordTenant(
				context,
				"support.messages.listed",
				"success",
				"{\"resultCount\":" + visibleRows.size()
						+ ",\"messageKind\":\"" + (messageKind == null ? "all" : messageKind.apiValue()) + "\"}",
				AuditEventResource.request(requestId));
		return new SupportRequestPage<>(visibleRows.stream().map(this::toMessageResponse).toList(), nextCursor);
	}

	@Transactional
	public RequestMessageResponse createMessage(
			OrganizationContext context,
			UUID requestId,
			CreateRequestMessageRequest request,
			String idempotencyKey) {
		RequestAccess access = requireRequestAccess(context, requestId);
		tenantAuthorizationService.requirePermission(context, SupportRequestPermissions.CREATE_MESSAGES);
		SupportRequest supportRequest = access.request();
		boolean owner = isOwner(context, supportRequest);
		RequestMessageKind messageKind = parseRequiredMessageKind(request.messageKind());

		if (owner) {
			requireOwnRead(context, access);
			if (messageKind != RequestMessageKind.CLARIFICATION) {
				throw new OrganizationAccessDeniedException();
			}
		}
		else {
			requireOrganizationRead(context, access);
			if (messageKind == RequestMessageKind.CLARIFICATION) {
				throw new OrganizationAccessDeniedException();
			}
		}
		OrganizationMembership actor = requireCurrentMembership(context);
		byte[] keyHash = idempotencyKeySupport.hashKey(idempotencyKey);
		byte[] fingerprint = idempotencyKeySupport.fingerprint(
				requestId.toString(), messageKind.apiValue(), request.body());
		var existing = requestMessageRepository
				.findByOrganization_OrganizationIdAndAuthorMembership_MembershipIdAndIdempotencyKeyHash(
						context.organizationId(), context.membershipId(), keyHash);
		if (existing.isPresent()) {
			RequestMessage prior = existing.get();
			if (!idempotencyKeySupport.matches(prior.getRequestFingerprint(), fingerprint)) {
				throw new SupportRequestConflictException();
			}
			return toMessageResponse(prior);
		}
		if (supportRequest.getStatus() == SupportRequestStatus.CLOSED) {
			throw new SupportRequestConflictException();
		}

		RequestMessage message = new RequestMessage(
				supportRequest.getOrganization(),
				supportRequest,
				actor,
				RequestMessageAuthorKind.MEMBERSHIP,
				messageKind,
				request.body(),
				Instant.now(),
				keyHash,
				fingerprint);
		try {
			requestMessageRepository.saveAndFlush(message);
		}
		catch (DataIntegrityViolationException exception) {
			if (isConstraintViolation(exception, "uq_request_message_idempotency")) {
				throw new SupportRequestConflictException();
			}
			throw exception;
		}
		auditService.recordTenant(
				context,
				"support.message.created",
				"success",
				"{\"messageKind\":\"" + messageKind.apiValue() + "\"}",
				AuditEventResource.request(requestId));
		return toMessageResponse(message);
	}

	private RequestAccess requireRequestAccess(OrganizationContext context, UUID requestId) {
		SupportRequest request = supportRequestRepository
				.findByOrganization_OrganizationIdAndRequestId(context.organizationId(), requestId)
				.orElseThrow(SupportRequestNotFoundException::new);
		boolean organizationWide = tenantAuthorizationService.hasPermission(
				context, SupportRequestPermissions.READ_ORGANIZATION);
		if (organizationWide) {
			return new RequestAccess(request, true);
		}
		if (isOwner(context, request)) {
			tenantAuthorizationService.requirePermission(context, SupportRequestPermissions.READ_OWN);
			return new RequestAccess(request, false);
		}
		throw new SupportRequestNotFoundException();
	}

	private void requireOwnRead(OrganizationContext context, RequestAccess access) {
		if (!access.organizationWide()) {
			tenantAuthorizationService.requirePermission(context, SupportRequestPermissions.READ_OWN);
		}
	}

	private void requireOrganizationRead(OrganizationContext context, RequestAccess access) {
		if (!access.organizationWide()) {
			tenantAuthorizationService.requirePermission(context, SupportRequestPermissions.READ_ORGANIZATION);
		}
	}

	private boolean isOwner(OrganizationContext context, SupportRequest request) {
		return request.getRequesterMembership().getMembershipId().equals(context.membershipId());
	}

	private OrganizationMembership requireCurrentMembership(OrganizationContext context) {
		OrganizationMembership membership = organizationMembershipRepository
				.findByOrganization_OrganizationIdAndMembershipIdAndStatus(
						context.organizationId(),
						context.membershipId(),
						OrganizationMembershipStatus.ACTIVE)
				.orElseThrow(OrganizationAccessDeniedException::new);
		if (membership.getIdentityPrincipal().getStatus() != IdentityPrincipalStatus.ACTIVE
				|| membership.getOrganization().getStatus() != OrganizationStatus.ACTIVE) {
			throw new OrganizationAccessDeniedException();
		}
		return membership;
	}

	private SupportRequestStatus parseStatus(String statusValue) {
		if (statusValue == null) {
			return null;
		}
		return parseRequiredStatus(statusValue);
	}

	private SupportRequestStatus parseRequiredStatus(String statusValue) {
		try {
			return SupportRequestStatus.fromApiValue(statusValue);
		}
		catch (IllegalArgumentException exception) {
			throw new InvalidSupportRequestRequestException();
		}
	}

	private RequestMessageKind parseMessageKind(String messageKindValue) {
		if (messageKindValue == null) {
			return null;
		}
		return parseRequiredMessageKind(messageKindValue);
	}

	private RequestMessageKind parseRequiredMessageKind(String messageKindValue) {
		try {
			return RequestMessageKind.fromApiValue(messageKindValue);
		}
		catch (IllegalArgumentException exception) {
			throw new InvalidSupportRequestRequestException();
		}
	}

	private void checkPageSize(int limit) {
		if (limit < 1 || limit > MAX_PAGE_SIZE) {
			throw new InvalidSupportRequestRequestException();
		}
	}

	private boolean isConstraintViolation(DataIntegrityViolationException exception, String constraintName) {
		for (Throwable cause = exception; cause != null; cause = cause.getCause()) {
			if (cause instanceof ConstraintViolationException violation
					&& constraintName.equalsIgnoreCase(violation.getConstraintName())) {
				return true;
			}
		}
		return false;
	}

	private SupportRequestSummary toSummary(SupportRequest request) {
		return new SupportRequestSummary(
				request.getRequestId(),
				request.getRequesterMembership().getMembershipId(),
				request.getAssignedToMembership() == null
						? null
						: request.getAssignedToMembership().getMembershipId(),
				request.getTitle(),
				request.getStatus(),
				request.getCreatedAt(),
				request.getUpdatedAt());
	}

	private SupportRequestDetail toDetail(SupportRequest request) {
		return new SupportRequestDetail(
				request.getRequestId(),
				request.getRequesterMembership().getMembershipId(),
				request.getAssignedToMembership() == null
						? null
						: request.getAssignedToMembership().getMembershipId(),
				request.getTitle(),
				request.getDescription(),
				request.getStatus(),
				request.getCreatedAt(),
				request.getUpdatedAt(),
				request.getResolvedAt(),
				request.getRowVersion());
	}

	private RequestMessageResponse toMessageResponse(RequestMessage message) {
		return new RequestMessageResponse(
				message.getMessageId(),
				message.getSupportRequest().getRequestId(),
				message.getAuthorMembership() == null
						? null
						: message.getAuthorMembership().getMembershipId(),
				message.getAuthorKind(),
				message.getMessageKind(),
				message.getBody(),
				message.getCreatedAt());
	}

	private record RequestAccess(SupportRequest request, boolean organizationWide) {
	}
}
