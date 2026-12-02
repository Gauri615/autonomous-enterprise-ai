package com.autonomousenterprise.api.tool;

import com.autonomousenterprise.api.audit.AuditService;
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
import com.autonomousenterprise.api.persistence.tool.ApprovalRequest;
import com.autonomousenterprise.api.persistence.tool.ApprovalRequestRepository;
import com.autonomousenterprise.api.persistence.tool.ApprovalStatus;
import com.autonomousenterprise.api.persistence.tool.OrganizationToolPolicy;
import com.autonomousenterprise.api.persistence.tool.OrganizationToolPolicyId;
import com.autonomousenterprise.api.persistence.tool.OrganizationToolPolicyRepository;
import com.autonomousenterprise.api.persistence.tool.ToolDefinition;
import com.autonomousenterprise.api.persistence.tool.ToolDefinitionRepository;
import com.autonomousenterprise.api.persistence.tool.ToolDefinitionStatus;
import com.autonomousenterprise.api.persistence.tool.ToolExecution;
import com.autonomousenterprise.api.persistence.tool.ToolExecutionAttempt;
import com.autonomousenterprise.api.persistence.tool.ToolExecutionAttemptRepository;
import com.autonomousenterprise.api.persistence.tool.ToolExecutionRepository;
import com.autonomousenterprise.api.persistence.tool.ToolExecutionStatus;
import com.autonomousenterprise.api.persistence.support.SupportRequestCursorCodec;
import com.autonomousenterprise.api.support.SupportRequestPage;
import com.autonomousenterprise.api.support.SupportRequestPermissions;
import com.autonomousenterprise.api.security.OrganizationContext;
import com.autonomousenterprise.api.security.TenantAuthorizationService;
import com.autonomousenterprise.api.support.IdempotencyKeySupport;
import com.autonomousenterprise.api.support.SupportRequestService;
import com.autonomousenterprise.api.tool.api.ToolExecutionResponse;
import com.autonomousenterprise.api.tool.api.ToolExecutionHistoryResponse;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.data.domain.PageRequest;
import java.time.Instant;
import java.util.HexFormat;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class ToolExecutionService {

	private final TenantAuthorizationService authorizationService;
	private final SupportRequestService supportRequestService;
	private final SupportRequestRepository supportRequestRepository;
	private final OrganizationRepository organizationRepository;
	private final OrganizationMembershipRepository membershipRepository;
	private final ApprovalRequestRepository approvalRepository;
	private final ToolExecutionRepository executionRepository;
	private final ToolExecutionAttemptRepository attemptRepository;
	private final ToolDefinitionRepository definitionRepository;
	private final OrganizationToolPolicyRepository policyRepository;
	private final ToolRegistry toolRegistry;
	private final IdempotencyKeySupport idempotencyKeySupport;
	private final AuditService auditService;
	private final SupportRequestCursorCodec cursorCodec;

	public ToolExecutionService(
			TenantAuthorizationService authorizationService,
			SupportRequestService supportRequestService,
			SupportRequestRepository supportRequestRepository,
			OrganizationRepository organizationRepository,
			OrganizationMembershipRepository membershipRepository,
			ApprovalRequestRepository approvalRepository,
			ToolExecutionRepository executionRepository,
			ToolExecutionAttemptRepository attemptRepository,
			ToolDefinitionRepository definitionRepository,
			OrganizationToolPolicyRepository policyRepository,
			ToolRegistry toolRegistry,
			IdempotencyKeySupport idempotencyKeySupport,
			AuditService auditService,
			SupportRequestCursorCodec cursorCodec) {
		this.authorizationService = authorizationService;
		this.supportRequestService = supportRequestService;
		this.supportRequestRepository = supportRequestRepository;
		this.organizationRepository = organizationRepository;
		this.membershipRepository = membershipRepository;
		this.approvalRepository = approvalRepository;
		this.executionRepository = executionRepository;
		this.attemptRepository = attemptRepository;
		this.definitionRepository = definitionRepository;
		this.policyRepository = policyRepository;
		this.toolRegistry = toolRegistry;
		this.idempotencyKeySupport = idempotencyKeySupport;
		this.auditService = auditService;
		this.cursorCodec = cursorCodec;
	}

	@Transactional
	public ToolExecutionResponse execute(
			OrganizationContext context, UUID approvalId, String idempotencyKey, String correlationId) {
		authorizationService.requirePermission(context, "tools:execute");
		ApprovalRequest reference = approvalRepository
				.findByOrganizationIdAndApprovalId(context.organizationId(), approvalId)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
		supportRequestService.get(context, reference.getRequestId());
		organizationRepository.findForUpdate(context.organizationId())
				.filter(organization -> organization.getStatus() == OrganizationStatus.ACTIVE)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN));
		SupportRequest request = supportRequestRepository
				.findForUpdate(context.organizationId(), reference.getRequestId())
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
		ApprovalRequest approval = approvalRepository
				.findForUpdate(context.organizationId(), reference.getRequestId(), approvalId)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
		byte[] keyHash = idempotencyKeySupport.hashKey(idempotencyKey);
		byte[] requestFingerprint = executionFingerprint(approval);

		var idempotentExecution = executionRepository.findForActorIdempotencyUpdate(
				context.organizationId(), context.membershipId(), keyHash);
		if (idempotentExecution.isPresent()) {
			ToolExecution prior = idempotentExecution.get();
			if (!prior.getApprovalId().equals(approvalId)
					|| !prior.matchesRequestFingerprint(requestFingerprint)
					|| prior.getStatus() != ToolExecutionStatus.COMPLETED) {
				throw new SupportRequestConflictException();
			}
			return ToolExecutionResponse.from(prior, toolRegistry);
		}

		var existing = executionRepository.findForApprovalUpdate(context.organizationId(), approvalId);
		if (existing.isPresent()) {
			ToolExecution prior = existing.get();
			if (!prior.matchesIdempotencyKeyHash(keyHash)
					|| !prior.matchesRequestFingerprint(requestFingerprint)
					|| prior.getStatus() != ToolExecutionStatus.COMPLETED) {
				throw new SupportRequestConflictException();
			}
			return ToolExecutionResponse.from(prior, toolRegistry);
		}

		if (approval.getStatus() != ApprovalStatus.APPROVED) {
			auditService.recordDenied(context, "tools:execute");
			throw new SupportRequestConflictException();
		}
		Instant now = Instant.now();
		if (!now.isBefore(approval.getExpiresAt())) {
			auditService.recordDenied(context, "tools:execute_expired_approval");
			throw new SupportRequestConflictException();
		}
		if (request.getStatus() != com.autonomousenterprise.api.persistence.support.SupportRequestStatus.IN_PROGRESS) {
			auditService.recordDenied(context, "tools:execute_request_state");
			throw new SupportRequestConflictException();
		}

		ToolDefinition definition = definitionRepository.findById(approval.getToolDefinitionId())
				.filter(candidate -> candidate.getStatus() == ToolDefinitionStatus.ACTIVE
						&& candidate.isSimulatedOnly()
						&& ToolRegistry.TOOL_KEY.equals(candidate.getToolKey())
						&& ToolRegistry.TOOL_VERSION.equals(candidate.getVersion()))
				.orElse(null);
		if (definition == null) {
			auditService.recordDenied(context, "tools:execute_tool_unavailable");
			throw new SupportRequestConflictException();
		}
		OrganizationToolPolicy policy = policyRepository
				.findById(new OrganizationToolPolicyId(
						context.organizationId(), approval.getToolDefinitionId(), approval.getPolicyVersion()))
				.filter(OrganizationToolPolicy::isEnabled)
				.filter(OrganizationToolPolicy::isApprovalRequired)
				.orElse(null);
		if (policy == null) {
			auditService.recordDenied(context, "tools:execute_policy_unavailable");
			throw new SupportRequestConflictException();
		}
		OrganizationToolPolicy latest = policyRepository
				.findTopById_OrganizationIdAndId_ToolDefinitionIdOrderById_PolicyVersionDesc(
						context.organizationId(), approval.getToolDefinitionId())
				.orElse(null);
		if (latest == null) {
			auditService.recordDenied(context, "tools:execute_policy_missing");
			throw new SupportRequestConflictException();
		}
		if (!latest.getId().equals(policy.getId())) {
			auditService.recordDenied(context, "tools:execute_stale_policy");
			throw new SupportRequestConflictException();
		}
		ToolRegistry.ValidatedAction action = toolRegistry.validateStored(
				definition.getToolKey(), definition.getVersion(), approval.getProposedAction());
		byte[] expectedProposalFingerprint = idempotencyKeySupport.fingerprint(
				context.organizationId().toString(),
				approval.getRequestId().toString(),
				definition.getToolDefinitionId().toString(),
				definition.getVersion(),
				Integer.toString(approval.getPolicyVersion()),
				action.canonicalArguments(),
				approval.getAgentRunId() == null ? "none" : approval.getAgentRunId().toString(),
				approval.getAgentDefinitionId() == null ? "none" : approval.getAgentDefinitionId().toString(),
				approval.getConfigVersion() == null ? "none" : approval.getConfigVersion().toString());
		if (!idempotencyKeySupport.matches(approval.getProposalFingerprint(), expectedProposalFingerprint)) {
			auditService.recordDenied(context, "tools:execute_proposal_mismatch");
			throw new SupportRequestConflictException();
		}

		OrganizationMembership executor = requireActiveMembership(context);
		ToolExecution execution = executionRepository.saveAndFlush(new ToolExecution(
				context.organizationId(),
				approvalId,
				approval.getRequestId(),
				approval.getToolDefinitionId(),
				approval.getPolicyVersion(),
				executor.getMembershipId(),
				correlationId,
				keyHash,
				requestFingerprint,
				now));
		execution.begin();
		String result = toolRegistry.simulate(action);
		execution.complete(result, Instant.now());
		executionRepository.saveAndFlush(execution);
		attemptRepository.saveAndFlush(new ToolExecutionAttempt(
				execution, 1, "success", null, result, now, execution.getCompletedAt()));
		auditService.recordTenant(
				context,
				"tool.execution.completed",
				"success",
				"{\"simulationOnly\":true,\"attempt\":1}",
				AuditEventResource.execution(
						request.getRequestId(),
						approval.getToolDefinitionId(),
						approval.getPolicyVersion(),
						approval.getApprovalId(),
						execution.getExecutionId(),
						1));
		return ToolExecutionResponse.from(execution, toolRegistry);
	}

	@Transactional
	public ToolExecutionResponse get(OrganizationContext context, UUID executionId) {
		authorizationService.requirePermission(context, "approvals:read");
		ToolExecution execution = executionRepository
				.findByOrganizationIdAndExecutionId(context.organizationId(), executionId)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
		supportRequestService.get(context, execution.getRequestId());
		return ToolExecutionResponse.from(execution, toolRegistry);
	}

	@Transactional
	public SupportRequestPage<ToolExecutionHistoryResponse> listHistory(
			OrganizationContext context, int limit, String cursor) {
		if (limit < 1 || limit > 100) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Page limit is out of range.");
		}
		authorizationService.requirePermission(context, "approvals:read");
		authorizationService.requirePermission(context, SupportRequestPermissions.READ_ORGANIZATION);
		var position = cursorCodec.decode(cursor, context, "tool-executions", null, "organization");
		List<ToolExecution> rows = executionRepository.findHistoryPage(
				context.organizationId(),
				position == null ? null : position.createdAt(),
				position == null ? null : position.recordId(),
				PageRequest.of(0, limit + 1));
		boolean hasMore = rows.size() > limit;
		List<ToolExecution> visibleRows = hasMore ? rows.subList(0, limit) : rows;
		String nextCursor = hasMore
				? cursorCodec.encode(
						context,
						"tool-executions",
						null,
						"organization",
						visibleRows.get(visibleRows.size() - 1).getStartedAt(),
						visibleRows.get(visibleRows.size() - 1).getExecutionId())
				: null;

		Map<UUID, ApprovalRequest> approvalsById = approvalRepository
				.findAllByOrganizationIdAndApprovalIdIn(
						context.organizationId(),
						visibleRows.stream().map(ToolExecution::getApprovalId).toList())
				.stream()
				.collect(Collectors.toMap(ApprovalRequest::getApprovalId, Function.identity()));
		Map<UUID, ToolDefinition> definitionsById = definitionRepository.findAllById(
						visibleRows.stream().map(ToolExecution::getToolDefinitionId).distinct().toList())
				.stream()
				.collect(Collectors.toMap(ToolDefinition::getToolDefinitionId, Function.identity()));
		List<ToolExecutionHistoryResponse> history = visibleRows.stream()
				.map(execution -> historyResponse(execution, approvalsById, definitionsById))
				.toList();
		auditService.recordTenant(
				context,
				"tool.execution_history.listed",
				"success",
				"{\"resultCount\":" + history.size() + "}",
				AuditEventResource.none());
		return new SupportRequestPage<>(history, nextCursor);
	}

	private ToolExecutionHistoryResponse historyResponse(
			ToolExecution execution,
			Map<UUID, ApprovalRequest> approvalsById,
			Map<UUID, ToolDefinition> definitionsById) {
		ApprovalRequest approval = approvalsById.get(execution.getApprovalId());
		ToolDefinition definition = definitionsById.get(execution.getToolDefinitionId());
		if (approval == null
				|| definition == null
				|| !approval.getOrganizationId().equals(execution.getOrganizationId())
				|| !approval.getRequestId().equals(execution.getRequestId())
				|| !approval.getToolDefinitionId().equals(execution.getToolDefinitionId())
				|| approval.getPolicyVersion() != execution.getPolicyVersion()) {
			throw new ResponseStatusException(
					HttpStatus.SERVICE_UNAVAILABLE, "Stored tool execution provenance is unavailable.");
		}
		return new ToolExecutionHistoryResponse(
				ToolExecutionResponse.from(execution, toolRegistry),
				approval.getAgentRunId(),
				approval.getAgentDefinitionId(),
				approval.getConfigVersion(),
				definition.getToolKey(),
				definition.getVersion(),
				approval.getPolicyVersion(),
				execution.getExecutedByMembershipId(),
				execution.getCorrelationId());
	}

	private byte[] executionFingerprint(ApprovalRequest approval) {
		return idempotencyKeySupport.fingerprint(
				approval.getApprovalId().toString(),
				HexFormat.of().formatHex(approval.getProposalFingerprint()),
				Integer.toString(approval.getPolicyVersion()));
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
}
