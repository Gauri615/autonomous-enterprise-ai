package com.autonomousenterprise.api.agent;

import com.autonomousenterprise.api.audit.AuditService;
import com.autonomousenterprise.api.agent.api.AgentRunStatusResponse;
import com.autonomousenterprise.api.agent.api.AgentRunOutcome;
import com.autonomousenterprise.api.ai.AnalysisCitation;
import com.autonomousenterprise.api.ai.AnalysisResponse;
import com.autonomousenterprise.api.ai.AnalysisResponse.Recommendation;
import com.autonomousenterprise.api.knowledge.api.KnowledgeRetrievalResult;
import com.autonomousenterprise.api.knowledge.api.KnowledgeCitationMetadata;
import com.autonomousenterprise.api.knowledge.KnowledgeService;
import com.autonomousenterprise.api.persistence.support.SupportRequestCursorCodec;
import com.autonomousenterprise.api.support.SupportRequestPage;
import com.autonomousenterprise.api.persistence.agent.AgentDefinition;
import com.autonomousenterprise.api.persistence.agent.AgentDefinitionRepository;
import com.autonomousenterprise.api.persistence.agent.AgentDefinitionStatus;
import com.autonomousenterprise.api.persistence.agent.AgentEvent;
import com.autonomousenterprise.api.persistence.agent.AgentEventRepository;
import com.autonomousenterprise.api.persistence.agent.AgentRun;
import com.autonomousenterprise.api.persistence.agent.AgentRunRepository;
import com.autonomousenterprise.api.persistence.agent.AgentRunStatus;
import com.autonomousenterprise.api.persistence.agent.OrganizationAgentConfig;
import com.autonomousenterprise.api.persistence.agent.OrganizationAgentConfigId;
import com.autonomousenterprise.api.persistence.agent.OrganizationAgentConfigRepository;
import com.autonomousenterprise.api.persistence.audit.AuditEvent;
import com.autonomousenterprise.api.persistence.audit.AuditEventResource;
import com.autonomousenterprise.api.persistence.audit.AuditEventRepository;
import com.autonomousenterprise.api.persistence.identity.IdentityPrincipalStatus;
import com.autonomousenterprise.api.persistence.identity.OrganizationMembership;
import com.autonomousenterprise.api.persistence.identity.OrganizationMembershipRepository;
import com.autonomousenterprise.api.persistence.identity.OrganizationMembershipStatus;
import com.autonomousenterprise.api.persistence.identity.OrganizationRepository;
import com.autonomousenterprise.api.persistence.identity.OrganizationStatus;
import com.autonomousenterprise.api.persistence.knowledge.KnowledgeChunk;
import com.autonomousenterprise.api.persistence.knowledge.KnowledgeChunkRepository;
import com.autonomousenterprise.api.persistence.knowledge.MessageSource;
import com.autonomousenterprise.api.persistence.knowledge.MessageSourceRepository;
import com.autonomousenterprise.api.persistence.support.RequestMessage;
import com.autonomousenterprise.api.persistence.support.RequestMessageAuthorKind;
import com.autonomousenterprise.api.persistence.support.RequestMessageKind;
import com.autonomousenterprise.api.persistence.support.RequestMessageRepository;
import com.autonomousenterprise.api.persistence.support.SupportRequest;
import com.autonomousenterprise.api.persistence.support.SupportRequestConflictException;
import com.autonomousenterprise.api.persistence.support.SupportRequestRepository;
import com.autonomousenterprise.api.persistence.support.SupportRequestStatus;
import com.autonomousenterprise.api.persistence.support.SupportRequestTransitionException;
import com.autonomousenterprise.api.security.OrganizationContext;
import com.autonomousenterprise.api.security.TenantAuthorizationService;
import com.autonomousenterprise.api.support.IdempotencyKeySupport;
import com.autonomousenterprise.api.support.SupportRequestPermissions;
import com.autonomousenterprise.api.support.SupportRequestService;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class AgentRunPersistenceService {

	private static final String AGENT_KEY = "it-support";
	private static final String AGENT_VERSION = "1";
	private static final int MAX_ATTEMPTS = 2;
	private static final Duration ABANDONED_RUN_AGE = Duration.ofSeconds(30);
	private static final List<String> ATTEMPT_START_EVENTS = List.of("RUN_STARTED", "RETRY_STARTED");

	private final TenantAuthorizationService authorizationService;
	private final SupportRequestService supportRequestService;
	private final SupportRequestRepository supportRequestRepository;
	private final OrganizationMembershipRepository membershipRepository;
	private final OrganizationRepository organizationRepository;
	private final AgentDefinitionRepository definitionRepository;
	private final OrganizationAgentConfigRepository configRepository;
	private final AgentRunRepository runRepository;
	private final AgentEventRepository eventRepository;
	private final AuditEventRepository auditEventRepository;
	private final AuditService auditService;
	private final RequestMessageRepository messageRepository;
	private final MessageSourceRepository messageSourceRepository;
	private final KnowledgeChunkRepository chunkRepository;
	private final KnowledgeService knowledgeService;
	private final SupportRequestCursorCodec cursorCodec;
	private final IdempotencyKeySupport idempotencyKeySupport;
	private final ObjectMapper objectMapper;

	public AgentRunPersistenceService(
			TenantAuthorizationService authorizationService,
			SupportRequestService supportRequestService,
			SupportRequestRepository supportRequestRepository,
			OrganizationMembershipRepository membershipRepository,
			OrganizationRepository organizationRepository,
			AgentDefinitionRepository definitionRepository,
			OrganizationAgentConfigRepository configRepository,
			AgentRunRepository runRepository,
			AgentEventRepository eventRepository,
			AuditEventRepository auditEventRepository,
			AuditService auditService,
			RequestMessageRepository messageRepository,
			MessageSourceRepository messageSourceRepository,
			KnowledgeChunkRepository chunkRepository,
			KnowledgeService knowledgeService,
			SupportRequestCursorCodec cursorCodec,
			IdempotencyKeySupport idempotencyKeySupport,
			ObjectMapper objectMapper) {
		this.authorizationService = authorizationService;
		this.supportRequestService = supportRequestService;
		this.supportRequestRepository = supportRequestRepository;
		this.membershipRepository = membershipRepository;
		this.organizationRepository = organizationRepository;
		this.definitionRepository = definitionRepository;
		this.configRepository = configRepository;
		this.runRepository = runRepository;
		this.eventRepository = eventRepository;
		this.auditEventRepository = auditEventRepository;
		this.auditService = auditService;
		this.messageRepository = messageRepository;
		this.messageSourceRepository = messageSourceRepository;
		this.chunkRepository = chunkRepository;
		this.knowledgeService = knowledgeService;
		this.cursorCodec = cursorCodec;
		this.idempotencyKeySupport = idempotencyKeySupport;
		this.objectMapper = objectMapper;
	}

	@Transactional
	public AgentRunStart begin(
			OrganizationContext context,
			UUID requestId,
			boolean includeTroubleshooting,
			String idempotencyKey,
			String correlationId) {
		authorizationService.requirePermission(context, SupportRequestPermissions.ANALYZE);
		supportRequestService.get(context, requestId);
		organizationRepository.findForUpdate(context.organizationId())
				.filter(candidate -> candidate.getStatus() == OrganizationStatus.ACTIVE)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN));
		SupportRequest request = supportRequestRepository
				.findForUpdate(context.organizationId(), requestId)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
		OrganizationMembership actor = requireCurrentMembershipForUpdate(context);
		byte[] keyHash = idempotencyKeySupport.hashKey(idempotencyKey);
		byte[] fingerprint = idempotencyKeySupport.fingerprint(
				requestId.toString(), Boolean.toString(includeTroubleshooting));
		Instant now = Instant.now();

		var existing = runRepository.findIdempotentForUpdate(
				context.organizationId(), context.membershipId(), keyHash);
		if (existing.isPresent()) {
			AgentRun run = existing.get();
			if (!idempotencyKeySupport.matches(run.getRequestFingerprint(), fingerprint)
					|| !run.getRequestId().equals(requestId)) {
				throw new SupportRequestConflictException();
			}
			if (run.getStatus() == AgentRunStatus.COMPLETED) {
				return new AgentRunStart(
						requestId,
						run.getAgentRunId(),
						run.getStatus(),
						run.getConfigVersion(),
						(int) attemptCount(run),
						request.getTitle(),
						request.getDescription(),
						0,
						false,
						readResult(run.getResultMetadata()),
						run.getResultMessageId(),
						run.getStartedAt(),
						run.getCompletedAt());
			}
			if (run.getStatus() == AgentRunStatus.RUNNING) {
				Instant latestAttempt = eventRepository.findLatestAttemptStart(
						context.organizationId(), run.getAgentRunId(), ATTEMPT_START_EVENTS);
				if (latestAttempt == null || latestAttempt.isAfter(now.minus(ABANDONED_RUN_AGE))) {
					throw new SupportRequestConflictException();
				}
				failLocked(run, request, "workflow_abandoned", now, "RUN_RECOVERED");
			}
			if (attemptCount(run) >= MAX_ATTEMPTS) {
				throw new SupportRequestConflictException();
			}
			OrganizationAgentConfig config = requireCurrentConfiguration(
					context.organizationId(), run.getAgentDefinitionId(), run.getConfigVersion());
			if (!config.isEnabled()) {
				throw new SupportRequestConflictException();
			}
			EffectiveConfiguration effective = effectiveConfiguration(config);
			requireTroubleshootingAllowed(includeTroubleshooting, effective.allowTroubleshooting());
			prepareRequestForRun(request, now);
			run.beginAttempt(now);
			int attemptNumber = (int) attemptCount(run) + 1;
			runRepository.save(run);
			appendEvent(run, attemptNumber == 1 ? "RUN_STARTED" : "RETRY_STARTED", "started",
					"{\"attempt\":" + attemptNumber + "}", now);
			appendAudit(run, "agent.run.started", "success",
					"{\"attempt\":" + attemptNumber + "}", now);
			return start(run, request, attemptNumber, effective);
		}

		AgentDefinition definition = definitionRepository
				.findByAgentKeyAndVersionAndStatus(
						AGENT_KEY, AGENT_VERSION, AgentDefinitionStatus.ACTIVE)
				.orElseThrow(() -> new ResponseStatusException(
						HttpStatus.SERVICE_UNAVAILABLE, "Agent definition is unavailable."));
		OrganizationAgentConfig config = configRepository
				.findTopById_OrganizationIdAndAgentDefinition_AgentDefinitionIdOrderById_ConfigVersionDesc(
						context.organizationId(), definition.getAgentDefinitionId())
				.filter(OrganizationAgentConfig::isEnabled)
				.orElseThrow(() -> new ResponseStatusException(
						HttpStatus.SERVICE_UNAVAILABLE, "The support agent is not enabled for this organization."));
		EffectiveConfiguration effective = effectiveConfiguration(config);
		requireTroubleshootingAllowed(includeTroubleshooting, effective.allowTroubleshooting());
		prepareRequestForRun(request, now);
		AgentRun run = runRepository.saveAndFlush(new AgentRun(
				request.getOrganization(),
				request,
				actor,
				config,
				correlationId,
				keyHash,
				fingerprint));
		appendEvent(run, "CREATED", "accepted", null, now);
		appendAudit(run, "agent.run.requested", "success", null, now);
		run.beginAttempt(now);
		runRepository.save(run);
		appendEvent(run, "RUN_STARTED", "started", "{\"attempt\":1}", now);
		appendAudit(run, "agent.run.started", "success", "{\"attempt\":1}", now);
		return start(run, request, 1, effective);
	}

	@Transactional
	public AgentRunOutcome complete(
			OrganizationContext context,
			UUID requestId,
			UUID agentRunId,
			int attemptNumber,
			AnalysisResponse response,
			List<KnowledgeRetrievalResult> retrievedSources,
			List<KnowledgeRetrievalResult> currentlyVisibleSources) {
		SupportRequest request = supportRequestRepository
				.findForUpdate(context.organizationId(), requestId)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
		AgentRun run = runRepository.findForUpdate(context.organizationId(), requestId, agentRunId)
				.orElseThrow(SupportRequestConflictException::new);
		if (run.getStatus() != AgentRunStatus.RUNNING || attemptCount(run) != attemptNumber) {
			throw new SupportRequestConflictException();
		}
		if (!response.requestId().equals(requestId)
				|| !response.agentRunId().equals(agentRunId)
				|| response.recommendation() == null
				|| response.decisionReason() == null
				|| !hasConsistentDecision(response)) {
			throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "The analysis response was invalid.");
		}
		if (request.getStatus() != SupportRequestStatus.IN_PROGRESS) {
			throw new SupportRequestConflictException();
		}
		validateCitations(response, retrievedSources);
		validateCitations(response, currentlyVisibleSources);
		List<KnowledgeChunk> chunks = loadCitedChunks(context.organizationId(), response);

		Instant now = Instant.now();
		RequestMessage message = messageRepository.saveAndFlush(new RequestMessage(
				request.getOrganization(),
				request,
				null,
				RequestMessageAuthorKind.AI,
				RequestMessageKind.RESPONSE,
				response.answer(),
				now,
				null,
				null));
		for (int index = 0; index < response.sources().size(); index++) {
			AnalysisCitation citation = response.sources().get(index);
			KnowledgeChunk chunk = chunks.stream()
					.filter(candidate -> candidate.getChunkId().equals(citation.chunkId()))
					.findFirst()
					.orElseThrow(() -> new ResponseStatusException(
							HttpStatus.BAD_GATEWAY, "The analysis citation was invalid."));
			messageSourceRepository.save(new MessageSource(message, chunk, index + 1, now));
		}

		if (response.recommendation() == Recommendation.answer) {
			if (response.sources().isEmpty()) {
				throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "The answer had no verified sources.");
			}
			transition(request, SupportRequestStatus.ANSWERED, now);
		}
		else if (response.recommendation() == Recommendation.escalate) {
			transition(request, SupportRequestStatus.ESCALATED, now);
		}
		String resultMetadata = writeResult(response);
		run.complete(resultMetadata, message.getMessageId(), now);
		runRepository.saveAndFlush(run);
		appendEvent(run, "DECISION", decisionName(response), decisionMetadata(response), now);
		appendEvent(run, "COMPLETED", "success", null, now);
		appendAudit(run, "agent.run.completed", "success", decisionMetadata(response), now);
		return AgentRunOutcome.from(run, response);
	}

	static boolean hasConsistentDecision(AnalysisResponse response) {
		return switch (response.decisionReason()) {
			case supported_information -> response.recommendation() == Recommendation.answer;
			case clarification_required -> response.recommendation() == Recommendation.clarify;
			case insufficient_evidence, sensitive_request, conflicting_evidence, uncertain,
					human_review_required -> response.recommendation() == Recommendation.escalate;
		};
	}

	@Transactional
	public void fail(
			OrganizationContext context,
			UUID requestId,
			UUID agentRunId,
			int attemptNumber,
			String failureCode) {
		SupportRequest request = supportRequestRepository
				.findForUpdate(context.organizationId(), requestId)
				.orElse(null);
		AgentRun run = runRepository.findForUpdate(context.organizationId(), requestId, agentRunId)
				.orElse(null);
		if (run == null || run.getStatus() != AgentRunStatus.RUNNING
				|| attemptCount(run) != attemptNumber) {
			return;
		}
		failLocked(run, request, safeFailureCode(failureCode), Instant.now(), "FAILED");
	}

	@Transactional
	public AgentRunStatusResponse getStatus(
			OrganizationContext context, UUID requestId, UUID agentRunId) {
		supportRequestService.get(context, requestId);
		AgentRun run = runRepository
				.findByOrganization_OrganizationIdAndRequestIdAndAgentRunId(
						context.organizationId(), requestId, agentRunId)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
		return AgentRunStatusResponse.from(run, (int) attemptCount(run));
	}

	@Transactional
	public SupportRequestPage<AgentRunOutcome> getAnalysisHistory(
			OrganizationContext context, UUID requestId, int limit, String cursor) {
		if (limit < 1 || limit > 100) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Page limit is out of range.");
		}
		supportRequestService.get(context, requestId);
		var position = cursorCodec.decode(cursor, context, "analysis-results", requestId, "completed");
		List<AgentRun> rows = runRepository.findCompletedPage(
				context.organizationId(),
				requestId,
				AgentRunStatus.COMPLETED,
				position == null ? null : position.createdAt(),
				position == null ? null : position.recordId(),
				PageRequest.of(0, limit + 1));
		boolean hasMore = rows.size() > limit;
		List<AgentRun> visibleRows = hasMore ? rows.subList(0, limit) : rows;
		String nextCursor = hasMore
				? cursorCodec.encode(
						context,
						"analysis-results",
						requestId,
						"completed",
						visibleRows.get(visibleRows.size() - 1).getCompletedAt(),
						visibleRows.get(visibleRows.size() - 1).getAgentRunId())
				: null;
		List<AgentRunOutcome> outcomes = visibleRows.stream()
				.map(run -> toVisibleOutcome(context, requestId, run))
				.toList();
		auditService.recordTenant(
				context,
				"agent.analysis_results.listed",
				"success",
				"{\"resultCount\":" + outcomes.size() + "}",
				AuditEventResource.request(requestId));
		return new SupportRequestPage<>(outcomes, nextCursor);
	}

	private AgentRunOutcome toVisibleOutcome(OrganizationContext context, UUID requestId, AgentRun run) {
		if (run.getResultMetadata() == null
				|| run.getResultMessageId() == null
				|| !run.getRequestId().equals(requestId)) {
			throw new ResponseStatusException(
					HttpStatus.SERVICE_UNAVAILABLE, "The stored analysis result is unavailable.");
		}
		AnalysisResponse stored = readResult(run.getResultMetadata());
		List<MessageSource> links = messageSourceRepository
				.findAllById_OrganizationIdAndId_MessageIdOrderBySourceRankAsc(
						context.organizationId(), run.getResultMessageId())
				.stream()
				.filter(link -> link.getMessage().getSupportRequest().getRequestId().equals(requestId))
				.toList();
		Map<UUID, KnowledgeCitationMetadata> visibleSources =
				knowledgeService.visibleCitationMetadata(
								context,
								links.stream().map(link -> link.getId().getChunkId()).toList())
						.stream()
						.collect(java.util.stream.Collectors.toMap(
								KnowledgeCitationMetadata::chunkId,
								source -> source));
		List<AnalysisCitation> citations = stored.sources().stream()
				.filter(citation -> links.stream()
						.anyMatch(link -> link.getId().getChunkId().equals(citation.chunkId())))
				.filter(citation -> {
					KnowledgeCitationMetadata source = visibleSources.get(citation.chunkId());
					return source != null && source.documentId().equals(citation.documentId());
				})
				.map(citation -> visibleSources.get(citation.chunkId()))
				.map(source -> new AnalysisCitation(
						source.documentId(),
						source.chunkId(),
						source.documentKey(),
						source.revision(),
						source.title(),
						source.sourceReference(),
						source.chunkNumber()))
				.toList();
		AnalysisResponse result = new AnalysisResponse(
				stored.requestId(),
				stored.agentRunId(),
				stored.recommendation(),
				stored.decisionReason(),
				stored.answer(),
				stored.suggestions(),
				citations);
		return AgentRunOutcome.from(run, result);
	}


	private void failLocked(
			AgentRun run,
			SupportRequest request,
			String failureCode,
			Instant at,
			String eventType) {
		run.fail(at);
		runRepository.save(run);
		if (request != null && request.getStatus() == SupportRequestStatus.IN_PROGRESS) {
			transition(request, SupportRequestStatus.FAILED, at);
		}
		String metadata = "{\"failureCode\":\"" + failureCode + "\"}";
		appendEvent(run, eventType, "failed", metadata, at);
		appendAudit(run, "agent.run.failed", "failure", metadata, at);
	}

	private void prepareRequestForRun(SupportRequest request, Instant at) {
		SupportRequestStatus status = request.getStatus();
		if (status == SupportRequestStatus.OPEN || status == SupportRequestStatus.FAILED) {
			transition(request, SupportRequestStatus.IN_PROGRESS, at);
		}
		else if (status != SupportRequestStatus.IN_PROGRESS) {
			throw new SupportRequestConflictException();
		}
	}

	private void transition(SupportRequest request, SupportRequestStatus target, Instant at) {
		try {
			request.transitionTo(target, at);
		}
		catch (SupportRequestTransitionException exception) {
			throw new SupportRequestConflictException();
		}
	}

	private AgentRunStart start(
			AgentRun run, SupportRequest request, int attemptNumber, EffectiveConfiguration effective) {
		return new AgentRunStart(
				run.getRequestId(),
				run.getAgentRunId(),
				run.getStatus(),
				run.getConfigVersion(),
				attemptNumber,
				request.getTitle(),
				request.getDescription(),
				effective.maxRetrievalResults(),
				effective.allowTroubleshooting(),
				null,
				null,
				run.getStartedAt(),
				null);
	}

	private OrganizationAgentConfig requireCurrentConfiguration(
			UUID organizationId, UUID agentDefinitionId, int configVersion) {
		OrganizationAgentConfig config = configRepository.findById(
						new OrganizationAgentConfigId(organizationId, agentDefinitionId, configVersion))
				.orElseThrow(SupportRequestConflictException::new);
		OrganizationAgentConfig latest = configRepository
				.findTopById_OrganizationIdAndAgentDefinition_AgentDefinitionIdOrderById_ConfigVersionDesc(
						organizationId, agentDefinitionId)
				.orElseThrow(SupportRequestConflictException::new);
		if (!latest.getId().equals(config.getId())) {
			throw new SupportRequestConflictException();
		}
		return config;
	}

	private EffectiveConfiguration effectiveConfiguration(OrganizationAgentConfig config) {
		try {
			JsonNode defaults = objectMapper.readTree(config.getAgentDefinition().getDefaultConfiguration());
			JsonNode overrides = config.getOverrides() == null
					? objectMapper.createObjectNode()
					: objectMapper.readTree(config.getOverrides());
			int maxResults = overrides.has("maxRetrievalResults")
					? overrides.path("maxRetrievalResults").asInt()
					: defaults.path("maxRetrievalResults").asInt(20);
			boolean allowTroubleshooting = overrides.has("allowTroubleshooting")
					? overrides.path("allowTroubleshooting").asBoolean()
					: defaults.path("allowTroubleshooting").asBoolean(false);
			if (maxResults < 1 || maxResults > 20) {
				throw new IllegalStateException("Stored agent retrieval limit is invalid.");
			}
			return new EffectiveConfiguration(maxResults, allowTroubleshooting);
		}
		catch (JsonProcessingException exception) {
			throw new IllegalStateException("Stored agent configuration is invalid.", exception);
		}
	}

	private void requireTroubleshootingAllowed(boolean requested, boolean configured) {
		if (requested && !configured) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Troubleshooting is not enabled.");
		}
	}

	private OrganizationMembership requireCurrentMembershipForUpdate(OrganizationContext context) {
		return membershipRepository.findForUpdate(
						context.organizationId(),
						context.membershipId(),
						OrganizationMembershipStatus.ACTIVE)
				.filter(membership -> membership.getIdentityPrincipal().getIdentityPrincipalId()
								.equals(context.identityPrincipalId())
						&& membership.getIdentityPrincipal().getStatus() == IdentityPrincipalStatus.ACTIVE
						&& membership.getOrganization().getStatus() == OrganizationStatus.ACTIVE)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN));
	}

	private long attemptCount(AgentRun run) {
		return eventRepository.countById_OrganizationIdAndId_AgentRunIdAndEventTypeIn(
				run.getOrganizationId(), run.getAgentRunId(), ATTEMPT_START_EVENTS);
	}

	private void appendEvent(
			AgentRun run, String eventType, String outcome, String metadata, Instant at) {
		int sequence = eventRepository.findMaximumSequence(
				run.getOrganizationId(), run.getAgentRunId()) + 1;
		eventRepository.save(new AgentEvent(run, sequence, eventType, outcome, null, metadata, at));
	}

	private void appendAudit(
			AgentRun run, String eventType, String outcome, String metadata, Instant at) {
		auditEventRepository.save(AuditEvent.forService(
				run.getSupportRequest().getOrganization(),
				"enterprise-api",
				eventType,
				outcome,
				run.getCorrelationId(),
				metadata,
				run.getRequestId(),
				run.getAgentRunId(),
				at));
	}

	private String writeResult(AnalysisResponse response) {
		try {
			return objectMapper.writeValueAsString(response);
		}
		catch (JsonProcessingException exception) {
			throw new IllegalStateException("Agent result could not be serialized.", exception);
		}
	}

	private AnalysisResponse readResult(String resultMetadata) {
		try {
			return objectMapper.readValue(resultMetadata, AnalysisResponse.class);
		}
		catch (JsonProcessingException | IllegalArgumentException exception) {
			throw new IllegalStateException("Persisted agent result could not be read.", exception);
		}
	}

	private void validateCitations(
			AnalysisResponse response, List<KnowledgeRetrievalResult> permittedSources) {
		Map<UUID, KnowledgeRetrievalResult> sourcesByChunk = new HashMap<>();
		for (KnowledgeRetrievalResult source : permittedSources) {
			if (source == null || sourcesByChunk.put(source.chunkId(), source) != null) {
				throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "The analysis citations were invalid.");
			}
		}
		Set<UUID> citedChunks = new HashSet<>();
		for (AnalysisCitation citation : response.sources()) {
			KnowledgeRetrievalResult source = citation == null ? null : sourcesByChunk.get(citation.chunkId());
			if (source == null
					|| !citedChunks.add(citation.chunkId())
					|| !matches(source, citation)) {
				throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "The analysis citations were invalid.");
			}
		}
	}

	private List<KnowledgeChunk> loadCitedChunks(UUID organizationId, AnalysisResponse response) {
		List<UUID> ids = response.sources().stream().map(AnalysisCitation::chunkId).toList();
		if (ids.size() != new HashSet<>(ids).size()) {
			throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "The analysis citations were invalid.");
		}
		List<KnowledgeChunk> chunks = ids.isEmpty()
				? List.of()
				: chunkRepository.findAllByOrganization_OrganizationIdAndChunkIdIn(organizationId, ids);
		if (chunks.size() != ids.size()) {
			throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "The analysis citations were invalid.");
		}
		for (KnowledgeChunk chunk : chunks) {
			AnalysisCitation citation = response.sources().stream()
					.filter(source -> source.chunkId().equals(chunk.getChunkId()))
					.findFirst()
					.orElseThrow(() -> new ResponseStatusException(
							HttpStatus.BAD_GATEWAY, "The analysis citations were invalid."));
			var document = chunk.getDocument();
			if (!document.getDocumentId().equals(citation.documentId())
					|| !document.getDocumentKey().equals(citation.documentKey())
					|| document.getRevision() != citation.revision()
					|| !document.getTitle().equals(citation.title())
					|| !java.util.Objects.equals(document.getSourceReference(), citation.sourceReference())
					|| chunk.getChunkNumber() != citation.chunkNumber()) {
				throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "The analysis citations were invalid.");
			}
		}
		return chunks;
	}

	private boolean matches(KnowledgeRetrievalResult source, AnalysisCitation citation) {
		return source.chunkId().equals(citation.chunkId())
				&& source.documentId().equals(citation.documentId())
				&& source.documentKey().equals(citation.documentKey())
				&& source.revision() == citation.revision()
				&& source.title().equals(citation.title())
				&& java.util.Objects.equals(source.sourceReference(), citation.sourceReference())
				&& source.chunkNumber() == citation.chunkNumber();
	}

	private String decisionMetadata(AnalysisResponse response) {
		return "{\"recommendation\":\"" + response.recommendation().name()
				+ "\",\"reason\":\"" + response.decisionReason().name() + "\"}";
	}

	private String decisionName(AnalysisResponse response) {
		return response.recommendation().name() + ":" + response.decisionReason().name();
	}

	private String safeFailureCode(String failureCode) {
		if (failureCode == null || !failureCode.matches("[a-z_]{1,48}")) {
			return "workflow_failed";
		}
		return failureCode;
	}

	private record EffectiveConfiguration(int maxRetrievalResults, boolean allowTroubleshooting) {
	}
}
