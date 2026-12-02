package com.autonomousenterprise.api.knowledge;

import com.autonomousenterprise.api.audit.AuditService;
import com.autonomousenterprise.api.persistence.audit.AuditEventResource;
import com.autonomousenterprise.api.persistence.identity.GrantStatus;
import com.autonomousenterprise.api.persistence.identity.IdentityPrincipalStatus;
import com.autonomousenterprise.api.persistence.identity.OrganizationMembership;
import com.autonomousenterprise.api.persistence.identity.OrganizationMembershipRepository;
import com.autonomousenterprise.api.persistence.identity.OrganizationMembershipStatus;
import com.autonomousenterprise.api.persistence.identity.OrganizationStatus;
import com.autonomousenterprise.api.persistence.identity.Role;
import com.autonomousenterprise.api.persistence.identity.RoleRepository;
import com.autonomousenterprise.api.persistence.identity.RoleStatus;
import com.autonomousenterprise.api.persistence.knowledge.KnowledgeAccessMode;
import com.autonomousenterprise.api.persistence.knowledge.KnowledgeChunk;
import com.autonomousenterprise.api.persistence.knowledge.KnowledgeChunkRepository;
import com.autonomousenterprise.api.persistence.knowledge.KnowledgeDocument;
import com.autonomousenterprise.api.persistence.knowledge.KnowledgeDocumentRepository;
import com.autonomousenterprise.api.persistence.knowledge.KnowledgeDocumentRoleGrant;
import com.autonomousenterprise.api.persistence.knowledge.KnowledgeDocumentRoleGrantRepository;
import com.autonomousenterprise.api.persistence.knowledge.KnowledgeDocumentStatus;
import com.autonomousenterprise.api.persistence.knowledge.KnowledgeDocumentUserGrant;
import com.autonomousenterprise.api.persistence.knowledge.KnowledgeDocumentUserGrantRepository;
import com.autonomousenterprise.api.security.OrganizationAccessDeniedException;
import com.autonomousenterprise.api.security.OrganizationContext;
import com.autonomousenterprise.api.security.TenantAuthorizationService;
import com.autonomousenterprise.api.support.SupportRequestPage;
import com.autonomousenterprise.api.knowledge.api.CreateKnowledgeDocumentRequest;
import com.autonomousenterprise.api.knowledge.api.IngestKnowledgeContentRequest;
import com.autonomousenterprise.api.knowledge.api.KnowledgeChunkResponse;
import com.autonomousenterprise.api.knowledge.api.KnowledgeCitationMetadata;
import com.autonomousenterprise.api.knowledge.api.KnowledgeDocumentResponse;
import com.autonomousenterprise.api.knowledge.api.KnowledgeGrantResponse;
import com.autonomousenterprise.api.knowledge.api.KnowledgeGrantSummaryResponse;
import com.autonomousenterprise.api.knowledge.api.KnowledgeRetrievalRequest;
import com.autonomousenterprise.api.knowledge.api.KnowledgeRetrievalResult;
import com.autonomousenterprise.api.knowledge.api.UpdateKnowledgeDocumentRequest;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.List;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class KnowledgeService {

	private static final int MAX_PAGE_SIZE = 100;
	private final KnowledgeDocumentRepository documentRepository;
	private final KnowledgeChunkRepository chunkRepository;
	private final KnowledgeDocumentRoleGrantRepository roleGrantRepository;
	private final KnowledgeDocumentUserGrantRepository userGrantRepository;
	private final OrganizationMembershipRepository membershipRepository;
	private final RoleRepository roleRepository;
	private final TenantAuthorizationService authorizationService;
	private final KnowledgeChunker chunker;
	private final KnowledgeCandidateRetriever candidateRetriever;
	private final KnowledgeCursorCodec cursorCodec;
	private final KnowledgeGrantCursorCodec grantCursorCodec;
	private final AuditService auditService;

	public KnowledgeService(
			KnowledgeDocumentRepository documentRepository,
			KnowledgeChunkRepository chunkRepository,
			KnowledgeDocumentRoleGrantRepository roleGrantRepository,
			KnowledgeDocumentUserGrantRepository userGrantRepository,
			OrganizationMembershipRepository membershipRepository,
			RoleRepository roleRepository,
			TenantAuthorizationService authorizationService,
			KnowledgeChunker chunker,
			KnowledgeCandidateRetriever candidateRetriever,
			KnowledgeCursorCodec cursorCodec,
			KnowledgeGrantCursorCodec grantCursorCodec,
			AuditService auditService) {
		this.documentRepository = documentRepository;
		this.chunkRepository = chunkRepository;
		this.roleGrantRepository = roleGrantRepository;
		this.userGrantRepository = userGrantRepository;
		this.membershipRepository = membershipRepository;
		this.roleRepository = roleRepository;
		this.authorizationService = authorizationService;
		this.chunker = chunker;
		this.candidateRetriever = candidateRetriever;
		this.cursorCodec = cursorCodec;
		this.grantCursorCodec = grantCursorCodec;
		this.auditService = auditService;
	}

	@Transactional
	public KnowledgeDocumentResponse createDocument(
			OrganizationContext context, CreateKnowledgeDocumentRequest request) {
		authorizationService.requirePermission(context, KnowledgePermissions.MANAGE_DOCUMENTS);
		OrganizationMembership curator = requireCurrentMembership(context);
		KnowledgeDocument document = new KnowledgeDocument(
				curator.getOrganization(),
				curator,
				request.documentKey(),
				request.revision(),
				request.title(),
				request.sourceReference(),
				request.accessMode());
		try {
			documentRepository.saveAndFlush(document);
		}

		private KnowledgeGrantSummaryResponse toUserGrantSummary(KnowledgeDocumentUserGrant grant) {
			return new KnowledgeGrantSummaryResponse(
					"user",
					grant.getDocumentUserGrantId(),
					grant.getMembership().getMembershipId(),
					grant.getMembership().getStatus().name(),
					grant.getStatus(),
					grant.getGrantedAt(),
					grant.getGrantedBy().getMembershipId(),
					grant.getRevokedAt(),
					grant.getRevokedBy() == null ? null : grant.getRevokedBy().getMembershipId());
		}

		private KnowledgeGrantSummaryResponse toRoleGrantSummary(KnowledgeDocumentRoleGrant grant) {
			return new KnowledgeGrantSummaryResponse(
					"role",
					grant.getDocumentRoleGrantId(),
					grant.getRole().getRoleId(),
					grant.getRole().getStatus().name(),
					grant.getStatus(),
					grant.getGrantedAt(),
					grant.getGrantedBy().getMembershipId(),
					grant.getRevokedAt(),
					grant.getRevokedBy() == null ? null : grant.getRevokedBy().getMembershipId());
		}
		catch (DataIntegrityViolationException exception) {
			if (isConstraintViolation(exception, "uq_knowledge_document_key_revision")) {
				throw new ResponseStatusException(HttpStatus.CONFLICT, "Document key and revision already exist.");
			}
			throw exception;
		}
		auditService.recordTenant(
				context,
				"knowledge.document.created",
				"success",
				"{\"accessMode\":\"" + request.accessMode().name() + "\"}",
				AuditEventResource.document(null, document.getDocumentId()));
		return toDocumentResponse(document);
	}

	@Transactional
	public KnowledgeDocumentResponse ingest(
			OrganizationContext context, UUID documentId, IngestKnowledgeContentRequest request) {
		authorizationService.requirePermission(context, KnowledgePermissions.MANAGE_DOCUMENTS);
		if (request.content().codePointCount(0, request.content().length())
				> KnowledgeChunker.MAX_DOCUMENT_CODE_POINTS) {
			throw new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE, "Document content exceeds the supported size.");
		}
		List<String> contentChunks;
		try {
			contentChunks = chunker.split(request.content());
		}
		catch (IllegalArgumentException exception) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Document content is invalid.");
		}

		KnowledgeDocument document = requireDocumentForUpdate(context, documentId);
		requireCurrentMembership(context);
		List<KnowledgeChunk> chunks = new java.util.ArrayList<>(contentChunks.size());
		for (int index = 0; index < contentChunks.size(); index++) {
			String content = contentChunks.get(index);
			chunks.add(new KnowledgeChunk(
					document.getOrganization(),
					document,
					index + 1,
					content,
					sha256(content.getBytes(StandardCharsets.UTF_8))));
		}
		try {
			document.completeIngestion(sha256(request.content().getBytes(StandardCharsets.UTF_8)));
		}
		catch (IllegalStateException exception) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "Document is not available for ingestion.");
		}
		chunkRepository.saveAll(chunks);
		documentRepository.save(document);
		auditService.recordTenant(
				context,
				"knowledge.document.ingested",
				"success",
				"{\"chunkCount\":" + chunks.size() + "}",
				AuditEventResource.document(null, document.getDocumentId()));
		return toDocumentResponse(document);
	}

	@Transactional
	public KnowledgePage<KnowledgeDocumentResponse> listDocuments(
			OrganizationContext context, int limit, String cursor) {
		checkPageSize(limit);
		authorizationService.requirePermission(context, KnowledgePermissions.READ_DOCUMENTS);
		KnowledgeCursorCodec.Position position = cursorCodec.decode(cursor, context);
		List<KnowledgeDocument> rows = documentRepository.findVisiblePage(
				context.organizationId(),
				context.membershipId(),
				KnowledgeDocumentStatus.ACTIVE,
				KnowledgeAccessMode.ORGANIZATION_WIDE,
				GrantStatus.ACTIVE,
				GrantStatus.ACTIVE,
				RoleStatus.ACTIVE,
				OrganizationMembershipStatus.ACTIVE,
				position == null ? null : position.createdAt(),
				position == null ? null : position.documentId(),
				PageRequest.of(0, limit + 1));
		boolean hasMore = rows.size() > limit;
		List<KnowledgeDocument> visibleRows = hasMore ? rows.subList(0, limit) : rows;
		String nextCursor = hasMore
				? cursorCodec.encode(
						context,
						visibleRows.get(visibleRows.size() - 1).getCreatedAt(),
						visibleRows.get(visibleRows.size() - 1).getDocumentId())
				: null;
		List<KnowledgeDocumentResponse> result = visibleRows.stream().map(this::toDocumentResponse).toList();
		auditService.recordTenant(
				context,
				"knowledge.documents.listed",
				"success",
				"{\"resultCount\":" + result.size() + "}",
				AuditEventResource.none());
		return new KnowledgePage<>(result, nextCursor);
	}

	@Transactional
	public KnowledgeDocumentResponse getDocument(OrganizationContext context, UUID documentId) {
		authorizationService.requirePermission(context, KnowledgePermissions.READ_DOCUMENTS);
		KnowledgeDocument document = findVisibleDocument(context, documentId)
				.orElseThrow(KnowledgeService::notFound);
		auditService.recordTenant(
				context, "knowledge.document.read", "success", null,
				AuditEventResource.document(null, document.getDocumentId()));
		return toDocumentResponse(document);
	}

	@Transactional
	public KnowledgeDocumentResponse getProcessingStatus(OrganizationContext context, UUID documentId) {
		authorizationService.requirePermission(context, KnowledgePermissions.MANAGE_DOCUMENTS);
		KnowledgeDocument document = documentRepository
				.findByOrganization_OrganizationIdAndDocumentId(context.organizationId(), documentId)
				.orElseThrow(KnowledgeService::notFound);
		auditService.recordTenant(
				context, "knowledge.document.status.read", "success", null,
				AuditEventResource.document(null, documentId));
		return toDocumentResponse(document);
	}

	@Transactional
	public KnowledgeDocumentResponse updateMetadata(
			OrganizationContext context, UUID documentId, UpdateKnowledgeDocumentRequest request) {
		authorizationService.requirePermission(context, KnowledgePermissions.MANAGE_DOCUMENTS);
		KnowledgeDocument document = requireDocumentForUpdate(context, documentId);
		try {
			document.updateMetadata(request.title(), request.sourceReference(), request.accessMode());
		}
		catch (IllegalStateException exception) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "Archived documents cannot be updated.");
		}
		auditService.recordTenant(
				context,
				"knowledge.document.updated",
				"success",
				"{\"accessMode\":\"" + request.accessMode().name() + "\"}",
				AuditEventResource.document(null, document.getDocumentId()));
		return toDocumentResponse(document);
	}

	@Transactional
	public KnowledgeDocumentResponse archive(OrganizationContext context, UUID documentId) {
		authorizationService.requirePermission(context, KnowledgePermissions.MANAGE_DOCUMENTS);
		KnowledgeDocument document = requireDocumentForUpdate(context, documentId);
		try {
			document.archive();
		}
		catch (IllegalStateException exception) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "Only active documents can be archived.");
		}
		auditService.recordTenant(
				context,
				"knowledge.document.archived",
				"success",
				null,
				AuditEventResource.document(null, document.getDocumentId()));
		return toDocumentResponse(document);
	}

	@Transactional
	public List<KnowledgeChunkResponse> getChunks(OrganizationContext context, UUID documentId) {
		authorizationService.requirePermission(context, KnowledgePermissions.READ_DOCUMENTS);
		KnowledgeDocument document = findVisibleDocument(context, documentId)
				.orElseThrow(KnowledgeService::notFound);
		List<KnowledgeChunkResponse> result = chunkRepository.findVisibleChunks(
						context.organizationId(),
						document.getDocumentId(),
						context.membershipId(),
						KnowledgeDocumentStatus.ACTIVE,
						KnowledgeAccessMode.ORGANIZATION_WIDE,
						GrantStatus.ACTIVE,
						GrantStatus.ACTIVE,
						RoleStatus.ACTIVE,
						OrganizationMembershipStatus.ACTIVE)
				.stream()
				.map(chunk -> new KnowledgeChunkResponse(
						chunk.getChunkId(), chunk.getChunkNumber(), chunk.getContent()))
				.toList();
		auditService.recordTenant(
				context,
				"knowledge.chunks.read",
				"success",
				"{\"chunkCount\":" + result.size() + "}",
				AuditEventResource.document(null, document.getDocumentId()));
		return result;
	}

	@Transactional
	public List<KnowledgeRetrievalResult> retrieve(
			OrganizationContext context, KnowledgeRetrievalRequest request) {
		authorizationService.requirePermission(context, KnowledgePermissions.RETRIEVE);
		String searchText = request.query().trim();
		if (searchText.isEmpty()) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A search phrase is required.");
		}
		List<KnowledgeRetrievalResult> results = candidateRetriever.retrieveVisibleCandidates(
						context, searchText, request.limit())
				.stream()
				.map(chunk -> new KnowledgeRetrievalResult(
						chunk.getDocument().getDocumentId(),
						chunk.getChunkId(),
						chunk.getDocument().getDocumentKey(),
						chunk.getDocument().getRevision(),
						chunk.getDocument().getTitle(),
						chunk.getDocument().getSourceReference(),
						chunk.getChunkNumber(),
						chunk.getContent()))
				.toList();
		auditService.recordTenant(
				context,
				"knowledge.retrieval.completed",
				"success",
				"{\"resultCount\":" + results.size() + "}",
				AuditEventResource.none());
		return results;
	}

	@Transactional(readOnly = true)
	public List<KnowledgeCitationMetadata> visibleCitationMetadata(
			OrganizationContext context, List<UUID> chunkIds) {
		if (chunkIds.isEmpty()) {
			return List.of();
		}
		if (!authorizationService.hasPermission(context, KnowledgePermissions.RETRIEVE)
				&& !authorizationService.hasPermission(context, KnowledgePermissions.READ_DOCUMENTS)) {
			return List.of();
		}

		List<KnowledgeChunk> candidates = chunkRepository.findAllByOrganization_OrganizationIdAndChunkIdIn(
				context.organizationId(), chunkIds.stream().distinct().toList());
		Set<UUID> visibleChunkIds = new HashSet<>();
		for (UUID documentId : candidates.stream()
				.map(chunk -> chunk.getDocument().getDocumentId())
				.distinct()
				.toList()) {
			visibleChunkIds.addAll(chunkRepository.findVisibleChunks(
							context.organizationId(),
							documentId,
							context.membershipId(),
							KnowledgeDocumentStatus.ACTIVE,
							KnowledgeAccessMode.ORGANIZATION_WIDE,
							GrantStatus.ACTIVE,
							GrantStatus.ACTIVE,
							RoleStatus.ACTIVE,
							OrganizationMembershipStatus.ACTIVE)
					.stream()
					.map(KnowledgeChunk::getChunkId)
					.toList());
		}
		return candidates.stream()
				.filter(chunk -> visibleChunkIds.contains(chunk.getChunkId()))
				.map(chunk -> new KnowledgeCitationMetadata(
						chunk.getDocument().getDocumentId(),
						chunk.getChunkId(),
						chunk.getDocument().getDocumentKey(),
						chunk.getDocument().getRevision(),
						chunk.getDocument().getTitle(),
						chunk.getDocument().getSourceReference(),
						chunk.getChunkNumber()))
				.toList();
	}

	@Transactional
	public List<KnowledgeRetrievalResult> retrieveVisibleChunks(
			OrganizationContext context, List<UUID> chunkIds) {
		authorizationService.requirePermission(context, KnowledgePermissions.RETRIEVE);
		if (chunkIds == null || chunkIds.isEmpty()) {
			return List.of();
		}
		if (chunkIds.size() > 20 || chunkIds.stream().anyMatch(java.util.Objects::isNull)) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Citation list is invalid.");
		}
		List<KnowledgeChunk> candidates = chunkRepository
				.findAllByOrganization_OrganizationIdAndChunkIdIn(context.organizationId(), chunkIds);
		Set<UUID> requestedIds = Set.copyOf(chunkIds);
		Set<UUID> visibleIds = candidates.stream()
				.map(chunk -> chunk.getDocument().getDocumentId())
				.distinct()
				.flatMap(documentId -> chunkRepository.findVisibleChunks(
								context.organizationId(),
								documentId,
								context.membershipId(),
								KnowledgeDocumentStatus.ACTIVE,
								KnowledgeAccessMode.ORGANIZATION_WIDE,
								GrantStatus.ACTIVE,
								GrantStatus.ACTIVE,
								RoleStatus.ACTIVE,
								OrganizationMembershipStatus.ACTIVE)
						.stream())
				.map(KnowledgeChunk::getChunkId)
				.filter(requestedIds::contains)
				.collect(Collectors.toSet());
		List<KnowledgeRetrievalResult> results = candidates.stream()
				.filter(chunk -> visibleIds.contains(chunk.getChunkId()))
				.map(chunk -> new KnowledgeRetrievalResult(
						chunk.getDocument().getDocumentId(),
						chunk.getChunkId(),
						chunk.getDocument().getDocumentKey(),
						chunk.getDocument().getRevision(),
						chunk.getDocument().getTitle(),
						chunk.getDocument().getSourceReference(),
						chunk.getChunkNumber(),
						chunk.getContent()))
				.toList();
		auditService.recordTenant(
				context,
				"knowledge.citations.revalidated",
				"success",
				"{\"resultCount\":" + results.size() + "}",
				AuditEventResource.none());
		return results;
	}

	@Transactional
	public KnowledgeGrantResponse grantUser(
			OrganizationContext context, UUID documentId, UUID targetMembershipId) {
		authorizationService.requirePermission(context, KnowledgePermissions.MANAGE_ACCESS);
		KnowledgeDocument document = requireDocumentForUpdate(context, documentId);
		requireRestrictedDocument(document);
		OrganizationMembership target = membershipRepository
				.findByOrganization_OrganizationIdAndMembershipIdAndStatus(
						context.organizationId(), targetMembershipId, OrganizationMembershipStatus.ACTIVE)
				.orElseThrow(KnowledgeService::notFound);
		if (target.getIdentityPrincipal().getStatus() != IdentityPrincipalStatus.ACTIVE) {
			throw notFound();
		}
		KnowledgeDocumentUserGrant active = userGrantRepository
				.findByOrganization_OrganizationIdAndDocument_DocumentIdAndMembership_MembershipIdAndStatus(
						context.organizationId(),
						documentId,
						targetMembershipId,
						GrantStatus.ACTIVE)
				.orElse(null);
		if (active != null) {
			return toUserGrantResponse(active);
		}
		OrganizationMembership actor = requireCurrentMembership(context);
		KnowledgeDocumentUserGrant grant = userGrantRepository.saveAndFlush(new KnowledgeDocumentUserGrant(
				document.getOrganization(), document, target, actor, Instant.now()));
		auditService.recordTenant(
				context,
				"knowledge.access.user_granted",
				"success",
				null,
				AuditEventResource.documentUserGrant(documentId, grant.getDocumentUserGrantId()));
		return toUserGrantResponse(grant);
	}

	@Transactional
	public KnowledgeGrantResponse grantRole(
			OrganizationContext context, UUID documentId, UUID targetRoleId) {
		authorizationService.requirePermission(context, KnowledgePermissions.MANAGE_ACCESS);
		KnowledgeDocument document = requireDocumentForUpdate(context, documentId);
		requireRestrictedDocument(document);
		Role target = roleRepository
				.findByOrganization_OrganizationIdAndRoleIdAndStatus(
						context.organizationId(), targetRoleId, RoleStatus.ACTIVE)
				.orElseThrow(KnowledgeService::notFound);
		KnowledgeDocumentRoleGrant active = roleGrantRepository
				.findByOrganization_OrganizationIdAndDocument_DocumentIdAndRole_RoleIdAndStatus(
						context.organizationId(), documentId, targetRoleId, GrantStatus.ACTIVE)
				.orElse(null);
		if (active != null) {
			return toRoleGrantResponse(active);
		}
		OrganizationMembership actor = requireCurrentMembership(context);
		KnowledgeDocumentRoleGrant grant = roleGrantRepository.saveAndFlush(new KnowledgeDocumentRoleGrant(
				document.getOrganization(), document, target, actor, Instant.now()));
		auditService.recordTenant(
				context,
				"knowledge.access.role_granted",
				"success",
				null,
				AuditEventResource.documentRoleGrant(documentId, grant.getDocumentRoleGrantId()));
		return toRoleGrantResponse(grant);
	}

	@Transactional
	public SupportRequestPage<KnowledgeGrantSummaryResponse> listUserGrants(
			OrganizationContext context, UUID documentId, int limit, String cursor) {
		checkPageSize(limit);
		authorizationService.requirePermission(context, KnowledgePermissions.MANAGE_ACCESS);
		requireDocumentForUpdate(context, documentId);
		var position = grantCursorCodec.decode(cursor, context, documentId, "user");
		List<KnowledgeDocumentUserGrant> rows = userGrantRepository.findPage(
				context.organizationId(),
				documentId,
				position == null ? null : position.grantedAt(),
				position == null ? null : position.grantId(),
				PageRequest.of(0, limit + 1));
		boolean hasMore = rows.size() > limit;
		List<KnowledgeDocumentUserGrant> visibleRows = hasMore ? rows.subList(0, limit) : rows;
		String nextCursor = hasMore
				? grantCursorCodec.encode(
						context,
						documentId,
						"user",
						visibleRows.get(visibleRows.size() - 1).getGrantedAt(),
						visibleRows.get(visibleRows.size() - 1).getDocumentUserGrantId())
				: null;
		auditService.recordTenant(
				context,
				"knowledge.access.user_grants.listed",
				"success",
				"{\"resultCount\":" + visibleRows.size() + "}",
				AuditEventResource.document(null, documentId));
		return new SupportRequestPage<>(
				visibleRows.stream().map(this::toUserGrantSummary).toList(), nextCursor);
	}

	@Transactional
	public SupportRequestPage<KnowledgeGrantSummaryResponse> listRoleGrants(
			OrganizationContext context, UUID documentId, int limit, String cursor) {
		checkPageSize(limit);
		authorizationService.requirePermission(context, KnowledgePermissions.MANAGE_ACCESS);
		requireDocumentForUpdate(context, documentId);
		var position = grantCursorCodec.decode(cursor, context, documentId, "role");
		List<KnowledgeDocumentRoleGrant> rows = roleGrantRepository.findPage(
				context.organizationId(),
				documentId,
				position == null ? null : position.grantedAt(),
				position == null ? null : position.grantId(),
				PageRequest.of(0, limit + 1));
		boolean hasMore = rows.size() > limit;
		List<KnowledgeDocumentRoleGrant> visibleRows = hasMore ? rows.subList(0, limit) : rows;
		String nextCursor = hasMore
				? grantCursorCodec.encode(
						context,
						documentId,
						"role",
						visibleRows.get(visibleRows.size() - 1).getGrantedAt(),
						visibleRows.get(visibleRows.size() - 1).getDocumentRoleGrantId())
				: null;
		auditService.recordTenant(
				context,
				"knowledge.access.role_grants.listed",
				"success",
				"{\"resultCount\":" + visibleRows.size() + "}",
				AuditEventResource.document(null, documentId));
		return new SupportRequestPage<>(
				visibleRows.stream().map(this::toRoleGrantSummary).toList(), nextCursor);
	}

	@Transactional
	public KnowledgeGrantResponse revokeUserGrant(
			OrganizationContext context, UUID documentId, UUID grantId) {
		authorizationService.requirePermission(context, KnowledgePermissions.MANAGE_ACCESS);
		KnowledgeDocument document = requireDocumentForUpdate(context, documentId);
		KnowledgeDocumentUserGrant grant = userGrantRepository
				.findByOrganization_OrganizationIdAndDocument_DocumentIdAndDocumentUserGrantId(
						context.organizationId(), document.getDocumentId(), grantId)
				.orElseThrow(KnowledgeService::notFound);
		try {
			grant.revoke(requireCurrentMembership(context), Instant.now());
		}
		catch (IllegalStateException exception) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "Grant is not active.");
		}
		auditService.recordTenant(
				context,
				"knowledge.access.user_revoked",
				"success",
				null,
				AuditEventResource.documentUserGrant(documentId, grantId));
		return toUserGrantResponse(grant);
	}

	@Transactional
	public KnowledgeGrantResponse revokeRoleGrant(
			OrganizationContext context, UUID documentId, UUID grantId) {
		authorizationService.requirePermission(context, KnowledgePermissions.MANAGE_ACCESS);
		KnowledgeDocument document = requireDocumentForUpdate(context, documentId);
		KnowledgeDocumentRoleGrant grant = roleGrantRepository
				.findByOrganization_OrganizationIdAndDocument_DocumentIdAndDocumentRoleGrantId(
						context.organizationId(), document.getDocumentId(), grantId)
				.orElseThrow(KnowledgeService::notFound);
		try {
			grant.revoke(requireCurrentMembership(context), Instant.now());
		}
		catch (IllegalStateException exception) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "Grant is not active.");
		}
		auditService.recordTenant(
				context,
				"knowledge.access.role_revoked",
				"success",
				null,
				AuditEventResource.documentRoleGrant(documentId, grantId));
		return toRoleGrantResponse(grant);
	}

	private java.util.Optional<KnowledgeDocument> findVisibleDocument(
			OrganizationContext context, UUID documentId) {
		return documentRepository.findVisibleDocument(
				context.organizationId(),
				documentId,
				context.membershipId(),
				KnowledgeDocumentStatus.ACTIVE,
				KnowledgeAccessMode.ORGANIZATION_WIDE,
				GrantStatus.ACTIVE,
				GrantStatus.ACTIVE,
				RoleStatus.ACTIVE,
				OrganizationMembershipStatus.ACTIVE);
	}

	private KnowledgeDocument requireDocumentForUpdate(OrganizationContext context, UUID documentId) {
		return documentRepository.findForUpdate(context.organizationId(), documentId)
				.orElseThrow(KnowledgeService::notFound);
	}

	private OrganizationMembership requireCurrentMembership(OrganizationContext context) {
		OrganizationMembership membership = membershipRepository
				.findByOrganization_OrganizationIdAndMembershipIdAndStatus(
						context.organizationId(),
						context.membershipId(),
						OrganizationMembershipStatus.ACTIVE)
				.orElseThrow(OrganizationAccessDeniedException::new);
		if (!membership.getIdentityPrincipal().getIdentityPrincipalId()
						.equals(context.identityPrincipalId())
				|| membership.getIdentityPrincipal().getStatus() != IdentityPrincipalStatus.ACTIVE
				|| membership.getOrganization().getStatus() != OrganizationStatus.ACTIVE) {
			throw new OrganizationAccessDeniedException();
		}
		return membership;
	}

	private void requireRestrictedDocument(KnowledgeDocument document) {
		if (document.getStatus() == KnowledgeDocumentStatus.ARCHIVED
				|| document.getAccessMode() != KnowledgeAccessMode.RESTRICTED) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "Access grants require a restricted document.");
		}
	}

	private void checkPageSize(int limit) {
		if (limit < 1 || limit > MAX_PAGE_SIZE) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Page limit is out of range.");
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

	private byte[] sha256(byte[] input) {
		try {
			return MessageDigest.getInstance("SHA-256").digest(input);
		}
		catch (NoSuchAlgorithmException exception) {
			throw new IllegalStateException("SHA-256 is required by the Java runtime.", exception);
		}
	}

	private KnowledgeDocumentResponse toDocumentResponse(KnowledgeDocument document) {
		return new KnowledgeDocumentResponse(
				document.getDocumentId(),
				document.getDocumentKey(),
				document.getRevision(),
				document.getTitle(),
				document.getSourceReference(),
				document.getAccessMode(),
				document.getStatus(),
				document.getCuratedByMembership() == null
						? null
						: document.getCuratedByMembership().getMembershipId(),
				document.getCreatedAt(),
				document.getUpdatedAt(),
				document.getRowVersion());
	}

	private KnowledgeGrantResponse toUserGrantResponse(KnowledgeDocumentUserGrant grant) {
		return new KnowledgeGrantResponse(
				grant.getDocumentUserGrantId(),
				grant.getMembership().getMembershipId(),
				grant.getStatus(),
				grant.getGrantedAt(),
				grant.getGrantedBy().getMembershipId(),
				grant.getRevokedAt(),
				grant.getRevokedBy() == null ? null : grant.getRevokedBy().getMembershipId());
	}

	private KnowledgeGrantResponse toRoleGrantResponse(KnowledgeDocumentRoleGrant grant) {
		return new KnowledgeGrantResponse(
				grant.getDocumentRoleGrantId(),
				grant.getRole().getRoleId(),
				grant.getStatus(),
				grant.getGrantedAt(),
				grant.getGrantedBy().getMembershipId(),
				grant.getRevokedAt(),
				grant.getRevokedBy() == null ? null : grant.getRevokedBy().getMembershipId());
	}

	private static ResponseStatusException notFound() {
		return new ResponseStatusException(HttpStatus.NOT_FOUND, "Knowledge resource was not found.");
	}
}
