package com.autonomousenterprise.api.knowledge.api;

import com.autonomousenterprise.api.correlation.CorrelationIdFilter;
import com.autonomousenterprise.api.knowledge.KnowledgeService;
import com.autonomousenterprise.api.security.OrganizationContextResolver;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.net.URI;
import java.util.List;
import java.util.UUID;
import org.slf4j.MDC;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import com.autonomousenterprise.api.support.api.ApiResponse;

@Validated
@RestController
@RequestMapping("/api/${enterprise.api.version}/knowledge")
public class KnowledgeController {

	private final OrganizationContextResolver contextResolver;
	private final KnowledgeService knowledgeService;

	public KnowledgeController(
			OrganizationContextResolver contextResolver,
			KnowledgeService knowledgeService) {
		this.contextResolver = contextResolver;
		this.knowledgeService = knowledgeService;
	}

	@PostMapping("/documents")
	public ResponseEntity<ApiResponse<KnowledgeDocumentResponse>> createDocument(
			@Valid @RequestBody CreateKnowledgeDocumentRequest request,
			HttpServletRequest servletRequest) {
		KnowledgeDocumentResponse created = knowledgeService.createDocument(
				contextResolver.require(servletRequest), request);
		URI location = ServletUriComponentsBuilder.fromCurrentRequestUri()
				.path("/{documentId}")
				.buildAndExpand(created.documentId())
				.toUri();
		return ResponseEntity.created(location).body(ApiResponse.resource(created, correlationId()));
	}

	@GetMapping("/documents")
	public ApiResponse<List<KnowledgeDocumentResponse>> listDocuments(
			@RequestParam(defaultValue = "20") @Min(1) @Max(100) int limit,
			@RequestParam(required = false) String cursor,
			HttpServletRequest servletRequest) {
		var page = knowledgeService.listDocuments(contextResolver.require(servletRequest), limit, cursor);
		return ApiResponse.page(page.data(), correlationId(), limit, page.nextCursor());
	}

	@GetMapping("/documents/{documentId}")
	public ApiResponse<KnowledgeDocumentResponse> getDocument(
			@PathVariable UUID documentId, HttpServletRequest servletRequest) {
		return ApiResponse.resource(
				knowledgeService.getDocument(contextResolver.require(servletRequest), documentId),
				correlationId());
	}

	@GetMapping("/documents/{documentId}/status")
	public ApiResponse<KnowledgeDocumentResponse> getProcessingStatus(
			@PathVariable UUID documentId, HttpServletRequest servletRequest) {
		return ApiResponse.resource(
				knowledgeService.getProcessingStatus(contextResolver.require(servletRequest), documentId),
				correlationId());
	}

	@PutMapping("/documents/{documentId}")
	public ApiResponse<KnowledgeDocumentResponse> updateMetadata(
			@PathVariable UUID documentId,
			@Valid @RequestBody UpdateKnowledgeDocumentRequest request,
			HttpServletRequest servletRequest) {
		return ApiResponse.resource(
				knowledgeService.updateMetadata(contextResolver.require(servletRequest), documentId, request),
				correlationId());
	}

	@PostMapping("/documents/{documentId}/ingestion")
	public ApiResponse<KnowledgeDocumentResponse> ingest(
			@PathVariable UUID documentId,
			@Valid @RequestBody IngestKnowledgeContentRequest request,
			HttpServletRequest servletRequest) {
		return ApiResponse.resource(
				knowledgeService.ingest(contextResolver.require(servletRequest), documentId, request),
				correlationId());
	}

	@GetMapping("/documents/{documentId}/chunks")
	public ApiResponse<List<KnowledgeChunkResponse>> getChunks(
			@PathVariable UUID documentId, HttpServletRequest servletRequest) {
		return ApiResponse.resource(
				knowledgeService.getChunks(contextResolver.require(servletRequest), documentId),
				correlationId());
	}

	@PostMapping("/documents/{documentId}/archive")
	public ApiResponse<KnowledgeDocumentResponse> archive(
			@PathVariable UUID documentId, HttpServletRequest servletRequest) {
		return ApiResponse.resource(
				knowledgeService.archive(contextResolver.require(servletRequest), documentId),
				correlationId());
	}

	@PostMapping("/documents/{documentId}/user-grants")
	public ResponseEntity<ApiResponse<KnowledgeGrantResponse>> grantUser(
			@PathVariable UUID documentId,
			@Valid @RequestBody KnowledgeAccessGrantRequest request,
			HttpServletRequest servletRequest) {
		KnowledgeGrantResponse grant = knowledgeService.grantUser(
				contextResolver.require(servletRequest), documentId, request.targetId());
		URI location = ServletUriComponentsBuilder.fromCurrentRequestUri()
				.path("/{grantId}")
				.buildAndExpand(grant.grantId())
				.toUri();
		return ResponseEntity.created(location).body(ApiResponse.resource(grant, correlationId()));
	}

	@GetMapping("/documents/{documentId}/user-grants")
	public ApiResponse<List<KnowledgeGrantSummaryResponse>> listUserGrants(
			@PathVariable UUID documentId,
			@RequestParam(defaultValue = "20") @Min(1) @Max(100) int limit,
			@RequestParam(required = false) String cursor,
			HttpServletRequest servletRequest) {
		var page = knowledgeService.listUserGrants(
				contextResolver.require(servletRequest), documentId, limit, cursor);
		return ApiResponse.page(page.data(), correlationId(), limit, page.nextCursor());
	}

	@DeleteMapping("/documents/{documentId}/user-grants/{grantId}")
	public ApiResponse<KnowledgeGrantResponse> revokeUserGrant(
			@PathVariable UUID documentId,
			@PathVariable UUID grantId,
			HttpServletRequest servletRequest) {
		return ApiResponse.resource(
				knowledgeService.revokeUserGrant(
						contextResolver.require(servletRequest), documentId, grantId),
				correlationId());
	}

	@PostMapping("/documents/{documentId}/role-grants")
	public ResponseEntity<ApiResponse<KnowledgeGrantResponse>> grantRole(
			@PathVariable UUID documentId,
			@Valid @RequestBody KnowledgeAccessGrantRequest request,
			HttpServletRequest servletRequest) {
		KnowledgeGrantResponse grant = knowledgeService.grantRole(
				contextResolver.require(servletRequest), documentId, request.targetId());
		URI location = ServletUriComponentsBuilder.fromCurrentRequestUri()
				.path("/{grantId}")
				.buildAndExpand(grant.grantId())
				.toUri();
		return ResponseEntity.created(location).body(ApiResponse.resource(grant, correlationId()));
	}

	@GetMapping("/documents/{documentId}/role-grants")
	public ApiResponse<List<KnowledgeGrantSummaryResponse>> listRoleGrants(
			@PathVariable UUID documentId,
			@RequestParam(defaultValue = "20") @Min(1) @Max(100) int limit,
			@RequestParam(required = false) String cursor,
			HttpServletRequest servletRequest) {
		var page = knowledgeService.listRoleGrants(
				contextResolver.require(servletRequest), documentId, limit, cursor);
		return ApiResponse.page(page.data(), correlationId(), limit, page.nextCursor());
	}

	@DeleteMapping("/documents/{documentId}/role-grants/{grantId}")
	public ApiResponse<KnowledgeGrantResponse> revokeRoleGrant(
			@PathVariable UUID documentId,
			@PathVariable UUID grantId,
			HttpServletRequest servletRequest) {
		return ApiResponse.resource(
				knowledgeService.revokeRoleGrant(
						contextResolver.require(servletRequest), documentId, grantId),
				correlationId());
	}

	@PostMapping("/retrieval")
	public ApiResponse<List<KnowledgeRetrievalResult>> retrieve(
			@Valid @RequestBody KnowledgeRetrievalRequest request,
			HttpServletRequest servletRequest) {
		return ApiResponse.resource(
				knowledgeService.retrieve(contextResolver.require(servletRequest), request),
				correlationId());
	}

	private String correlationId() {
		return MDC.get(CorrelationIdFilter.MDC_KEY);
	}
}
