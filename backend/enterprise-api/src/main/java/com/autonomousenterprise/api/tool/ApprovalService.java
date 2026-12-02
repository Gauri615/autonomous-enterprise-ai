package com.autonomousenterprise.api.tool;

import com.autonomousenterprise.api.audit.AuditService;
import com.autonomousenterprise.api.persistence.agent.AgentRun;
import com.autonomousenterprise.api.persistence.agent.AgentRunRepository;
import com.autonomousenterprise.api.persistence.agent.AgentRunStatus;
import com.autonomousenterprise.api.persistence.audit.AuditEventResource;
import com.autonomousenterprise.api.persistence.identity.IdentityPrincipalStatus;
import com.autonomousenterprise.api.persistence.identity.OrganizationMembership;
import com.autonomousenterprise.api.persistence.identity.OrganizationMembershipRepository;
import com.autonomousenterprise.api.persistence.identity.OrganizationMembershipStatus;
import com.autonomousenterprise.api.persistence.identity.OrganizationRepository;
import com.autonomousenterprise.api.persistence.identity.OrganizationStatus;
import com.autonomousenterprise.api.persistence.support.SupportRequest;
import com.autonomousenterprise.api.persistence.support.SupportRequestConflictException;
import com.autonomousenterprise.api.persistence.support.SupportRequestRepository;
import com.autonomousenterprise.api.persistence.support.SupportRequestStatus;
import com.autonomousenterprise.api.persistence.support.SupportRequestTransitionException;
import com.autonomousenterprise.api.persistence.tool.ApprovalRequest;
import com.autonomousenterprise.api.persistence.tool.ApprovalRequestRepository;
import com.autonomousenterprise.api.persistence.tool.ApprovalStatus;
import com.autonomousenterprise.api.persistence.tool.OrganizationToolPolicy;
import com.autonomousenterprise.api.persistence.tool.OrganizationToolPolicyRepository;
import com.autonomousenterprise.api.persistence.tool.ToolDefinition;
import com.autonomousenterprise.api.persistence.tool.ToolDefinitionRepository;
import com.autonomousenterprise.api.persistence.tool.ToolDefinitionStatus;
import com.autonomousenterprise.api.security.OrganizationAccessDeniedException;
import com.autonomousenterprise.api.security.OrganizationContext;
import com.autonomousenterprise.api.security.TenantAuthorizationService;
import com.autonomousenterprise.api.support.IdempotencyKeySupport;
import com.autonomousenterprise.api.support.SupportRequestService;
import com.autonomousenterprise.api.tool.api.ApprovalDecisionRequest;
import com.autonomousenterprise.api.tool.api.ApprovalResponse;
import com.autonomousenterprise.api.tool.api.CreateApprovalRequest;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.PageRequest;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class ApprovalService {

	private static final Duration APPROVAL_VALIDITY = Duration.ofMinutes(15);

	private final TenantAuthorizationService authorizationService;
	private final SupportRequestService supportRequestService;
	private final SupportRequestRepository supportRequestRepository;
	private final OrganizationRepository organizationRepository;
	private final OrganizationMembershipRepository membershipRepository;
	private final ToolDefinitionRepository definitionRepository;
	private final OrganizationToolPolicyRepository policyRepository;
	private final AgentRunRepository agentRunRepository;
	private final ApprovalRequestRepository approvalRepository;
	private final ToolRegistry toolRegistry;
	private final IdempotencyKeySupport idempotencyKeySupport;
	private final AuditService auditService;

	public ApprovalService(
			TenantAuthorizationService authorizationService,
			SupportRequestService supportRequestService,
			SupportRequestRepository supportRequestRepository,
			OrganizationRepository organizationRepository,
			OrganizationMembershipRepository membershipRepository,
			ToolDefinitionRepository definitionRepository,
			OrganizationToolPolicyRepository policyRepository,
			AgentRunRepository agentRunRepository,
			ApprovalRequestRepository approvalRepository,
			ToolRegistry toolRegistry,
			IdempotencyKeySupport idempotencyKeySupport,
			AuditService auditService) {
		this.authorizationService = authorizationService;
		this.supportRequestService = supportRequestService;
		this.supportRequestRepository = supportRequestRepository;
		this.organizationRepository = organizationRepository;
		this.membershipRepository = membershipRepository;
		this.definitionRepository = definitionRepository;
		this.policyRepository = policyRepository;
		this.agentRunRepository = agentRunRepository;
		this.approvalRepository = approvalRepository;
		this.toolRegistry = toolRegistry;
		this.idempotencyKeySupport = idempotencyKeySupport;
		this.auditService = auditService;
	}

	@Transactional
	public ApprovalResponse create(
			OrganizationContext context,
			java.util.UUID requestId,
			CreateApprovalRequest command,
			String idempotencyKey) {
		authorizationService.requirePermission(context, "approvals:create");
		supportRequestService.get(context, requestId);
		var organization = organizationRepository.findForUpdate(context.organizationId())
				.filter(candidate -> candidate.getStatus() == OrganizationStatus.ACTIVE)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN));
		SupportRequest request = supportRequestRepository.findForUpdate(context.organizationId(), requestId)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
		OrganizationMembership requester = requireActiveMembership(context);
		ToolRegistry.ValidatedAction action;
		try {
			action = toolRegistry.validate(command.toolKey(), command.toolVersion(), command.arguments());
		}
		catch (IllegalArgumentException exception) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The simulated tool proposal is invalid.");
		}

		byte[] keyHash = idempotencyKeySupport.hashKey(idempotencyKey);
		String runValue = command.agentRunId() == null ? "none" : command.agentRunId().toString();
		byte[] requestFingerprint = idempotencyKeySupport.fingerprint(
				requestId.toString(), command.toolKey(), command.toolVersion(), action.canonicalArguments(), runValue);
		var existing = approvalRepository.findIdempotentForUpdate(
				context.organizationId(), context.membershipId(), keyHash);
		if (existing.isPresent()) {
			ApprovalRequest prior = existing.get();
			if (!prior.getRequestId().equals(requestId)
					|| !idempotencyKeySupport.matches(prior.getRequestFingerprint(), requestFingerprint)) {
				throw new SupportRequestConflictException();
			}
			return toResponse(prior);
		}

		List<ApprovalRequest> pending = approvalRepository.findByRequestAndStatus(
				context.organizationId(), requestId, ApprovalStatus.PENDING);
		Instant now = Instant.now();
		for (ApprovalRequest approval : pending) {
			expireIfNeeded(context, request, approval, now);
		}
		if (approvalRepository.findByRequestAndStatus(
						context.organizationId(), requestId, ApprovalStatus.PENDING)
				.stream().findAny().isPresent()) {
			throw new SupportRequestConflictException();
		}
		if (request.getStatus() != SupportRequestStatus.OPEN
				&& request.getStatus() != SupportRequestStatus.IN_PROGRESS) {
			throw new SupportRequestConflictException();
		}

		ToolDefinition definition = definitionRepository
				.findByToolKeyAndVersionAndStatus(
						command.toolKey(), command.toolVersion(), ToolDefinitionStatus.ACTIVE)
				.filter(ToolDefinition::isSimulatedOnly)
				.orElseThrow(() -> new ResponseStatusException(
						HttpStatus.CONFLICT, "The simulated tool is not available."));
		OrganizationToolPolicy policy = policyRepository
				.findTopById_OrganizationIdAndId_ToolDefinitionIdOrderById_PolicyVersionDesc(
						context.organizationId(), definition.getToolDefinitionId())
				.orElseThrow(() -> new ResponseStatusException(
						HttpStatus.CONFLICT, "No organization policy enables this tool."));
		if (!policy.isEnabled() || !policy.isApprovalRequired()) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "The tool is not enabled for this organization.");
		}

		AgentRun run = null;
		if (command.agentRunId() != null) {
			run = agentRunRepository
					.findByOrganization_OrganizationIdAndRequestIdAndAgentRunId(
							context.organizationId(), requestId, command.agentRunId())
					.filter(candidate -> candidate.getStatus() == AgentRunStatus.COMPLETED)
					.orElseThrow(() -> new SupportRequestConflictException());
		}
		String policyContext = "{\"policyVersion\":" + policy.getId().getPolicyVersion()
				+ ",\"approvalRequired\":true,\"simulationOnly\":true}";
		byte[] proposalFingerprint = idempotencyKeySupport.fingerprint(
				context.organizationId().toString(),
				requestId.toString(),
				definition.getToolDefinitionId().toString(),
				definition.getVersion(),
				Integer.toString(policy.getId().getPolicyVersion()),
				action.canonicalArguments(),
				run == null ? "none" : run.getAgentRunId().toString(),
				run == null ? "none" : run.getAgentDefinitionId().toString(),
				run == null ? "none" : Integer.toString(run.getConfigVersion()));

		ApprovalRequest approval;
		try {
			approval = approvalRepository.saveAndFlush(new ApprovalRequest(
					organization.getOrganizationId(),
					requestId,
					run == null ? null : run.getAgentRunId(),
					run == null ? null : run.getAgentDefinitionId(),
					run == null ? null : run.getConfigVersion(),
					definition.getToolDefinitionId(),
					policy.getId().getPolicyVersion(),
					requester.getMembershipId(),
					action.canonicalArguments(),
					proposalFingerprint,
					policyContext,
					keyHash,
					requestFingerprint,
					now,
					now.plus(APPROVAL_VALIDITY)));
		}
		catch (DataIntegrityViolationException exception) {
			if (isConstraintViolation(exception, "uq_approval_idempotency")) {
				throw new SupportRequestConflictException();
			}
			throw exception;
		}
		try {
			if (request.getStatus() == SupportRequestStatus.OPEN) {
				request.transitionTo(SupportRequestStatus.IN_PROGRESS, now);
			}
			request.transitionTo(SupportRequestStatus.AWAITING_APPROVAL, now);
		}
		catch (SupportRequestTransitionException exception) {
			throw new SupportRequestConflictException();
		}
		auditService.recordTenant(
				context,
				"support.request.status.changed",
				"success",
				"{\"status\":\"AWAITING_APPROVAL\"}",
				AuditEventResource.request(requestId));
		auditService.recordTenant(
				context,
				"approval.requested",
				"success",
				"{\"status\":\"PENDING\",\"expiresAt\":\"" + approval.getExpiresAt() + "\"}",
				AuditEventResource.approval(
						requestId,
						approval.getAgentRunId(),
						approval.getAgentDefinitionId(),
						approval.getConfigVersion(),
						approval.getToolDefinitionId(),
						approval.getPolicyVersion(),
						approval.getApprovalId()));
		return toResponse(approval);
	}

	@Transactional
	public ApprovalResponse get(OrganizationContext context, java.util.UUID requestId, java.util.UUID approvalId) {
		authorizationService.requirePermission(context, "approvals:read");
		supportRequestService.get(context, requestId);
		SupportRequest request = supportRequestRepository.findForUpdate(context.organizationId(), requestId)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
		ApprovalRequest approval = approvalRepository
				.findForUpdate(context.organizationId(), requestId, approvalId)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
		expireIfNeeded(context, request, approval, Instant.now());
		return toResponse(approval);
	}

	@Transactional
	public ApprovalResponse get(OrganizationContext context, UUID approvalId) {
		authorizationService.requirePermission(context, "approvals:read");
		ApprovalRequest reference = approvalRepository
				.findByOrganizationIdAndApprovalId(context.organizationId(), approvalId)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
		return get(context, reference.getRequestId(), approvalId);
	}

	@Transactional(readOnly = true)
	public List<ApprovalResponse> list(OrganizationContext context, ApprovalStatus status, int limit) {
		authorizationService.requirePermission(context, "approvals:read");
		if (limit < 1 || limit > 100) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Approval page size is invalid.");
		}
		ApprovalStatus requestedStatus = status == null ? ApprovalStatus.PENDING : status;
		return approvalRepository.findByOrganizationAndStatus(
						context.organizationId(),
						requestedStatus,
						requestedStatus != ApprovalStatus.PENDING,
						Instant.now(),
						PageRequest.of(0, limit))
				.stream()
				.map(this::toResponse)
				.toList();
	}

	@Transactional
	public ApprovalResponse decide(
			OrganizationContext context,
			java.util.UUID requestId,
			java.util.UUID approvalId,
			ApprovalDecisionRequest.Decision decision) {
		authorizationService.requirePermission(context, "approvals:review");
		supportRequestService.get(context, requestId);
		organizationRepository.findForUpdate(context.organizationId())
				.filter(candidate -> candidate.getStatus() == OrganizationStatus.ACTIVE)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN));
		SupportRequest request = supportRequestRepository.findForUpdate(context.organizationId(), requestId)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
		ApprovalRequest approval = approvalRepository
				.findForUpdate(context.organizationId(), requestId, approvalId)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
		Instant now = Instant.now();
		if (expireIfNeeded(context, request, approval, now)) {
			return toResponse(approval);
		}
		if (approval.getStatus() != ApprovalStatus.PENDING) {
			auditService.recordDenied(context, "approvals:already_decided");
			throw new SupportRequestConflictException();
		}
		if (approval.getRequestedByMembershipId().equals(context.membershipId())) {
			auditService.recordDenied(context, "approvals:self_review");
			throw new OrganizationAccessDeniedException();
		}
		if (decision == ApprovalDecisionRequest.Decision.APPROVE) {
			OrganizationToolPolicy latest = policyRepository
					.findTopById_OrganizationIdAndId_ToolDefinitionIdOrderById_PolicyVersionDesc(
							context.organizationId(), approval.getToolDefinitionId())
					.orElseThrow(SupportRequestConflictException::new);
			if (!latest.isEnabled()
					|| !latest.isApprovalRequired()
					|| latest.getId().getPolicyVersion() != approval.getPolicyVersion()) {
				auditService.recordDenied(context, "approvals:stale_policy");
				throw new SupportRequestConflictException();
			}
		}
		OrganizationMembership reviewer = requireActiveMembership(context);
		ApprovalStatus target = decision == ApprovalDecisionRequest.Decision.APPROVE
				? ApprovalStatus.APPROVED
				: ApprovalStatus.REJECTED;
		approval.decide(target, reviewer.getMembershipId(), now);
		resumeRequest(context, request, now, "approval_decision");
		auditService.recordTenant(
				context,
				target == ApprovalStatus.APPROVED ? "approval.approved" : "approval.rejected",
				"success",
				"{\"status\":\"" + target.name() + "\"}",
				AuditEventResource.approval(
						requestId,
						approval.getAgentRunId(),
						approval.getAgentDefinitionId(),
						approval.getConfigVersion(),
						approval.getToolDefinitionId(),
						approval.getPolicyVersion(),
						approval.getApprovalId()));
		return toResponse(approval);
	}

	@Transactional
	public ApprovalResponse decide(
			OrganizationContext context,
			UUID approvalId,
			ApprovalDecisionRequest.Decision decision) {
		authorizationService.requirePermission(context, "approvals:review");
		ApprovalRequest reference = approvalRepository
				.findByOrganizationIdAndApprovalId(context.organizationId(), approvalId)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
		if (reference.getRequestedByMembershipId().equals(context.membershipId())) {
			auditService.recordDenied(context, "approvals:self_review");
			throw new OrganizationAccessDeniedException();
		}
		return decide(context, reference.getRequestId(), approvalId, decision);
	}

	private boolean expireIfNeeded(
			OrganizationContext context, SupportRequest request, ApprovalRequest approval, Instant now) {
		if (!approval.expire(now)) {
			return false;
		}
		resumeRequest(context, request, now, "approval_expired");
		auditService.recordTenant(
				context,
				"approval.expired",
				"success",
				"{\"status\":\"EXPIRED\"}",
				AuditEventResource.approval(
						request.getRequestId(),
						approval.getAgentRunId(),
						approval.getAgentDefinitionId(),
						approval.getConfigVersion(),
						approval.getToolDefinitionId(),
						approval.getPolicyVersion(),
						approval.getApprovalId()));
		return true;
	}

	private void resumeRequest(OrganizationContext context, SupportRequest request, Instant at, String reason) {
		if (request.getStatus() == SupportRequestStatus.AWAITING_APPROVAL) {
			try {
				request.transitionTo(SupportRequestStatus.IN_PROGRESS, at);
			}
			catch (SupportRequestTransitionException exception) {
				throw new SupportRequestConflictException();
			}
			auditService.recordTenant(
					context,
					"support.request.status.changed",
					"success",
					"{\"status\":\"IN_PROGRESS\",\"reason\":\"" + reason + "\"}",
					AuditEventResource.request(request.getRequestId()));
		}
	}

	private OrganizationMembership requireActiveMembership(OrganizationContext context) {
		return membershipRepository.findForUpdate(
						context.organizationId(), context.membershipId(), OrganizationMembershipStatus.ACTIVE)
				.filter(membership -> membership.getIdentityPrincipal().getIdentityPrincipalId()
								.equals(context.identityPrincipalId())
						&& membership.getIdentityPrincipal().getStatus() == IdentityPrincipalStatus.ACTIVE
						&& membership.getOrganization().getStatus() == OrganizationStatus.ACTIVE)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN));
	}

	private ApprovalResponse toResponse(ApprovalRequest approval) {
		ToolDefinition definition = definitionRepository.findById(approval.getToolDefinitionId())
				.orElseThrow(() -> new IllegalStateException("Approval tool definition is missing."));
		return ApprovalResponse.from(approval, definition, toolRegistry);
	}

	private boolean isConstraintViolation(Throwable failure, String constraintName) {
		for (Throwable current = failure; current != null; current = current.getCause()) {
			if (current instanceof ConstraintViolationException violation
					&& constraintName.equalsIgnoreCase(violation.getConstraintName())) {
				return true;
			}
		}
		return false;
	}
}
