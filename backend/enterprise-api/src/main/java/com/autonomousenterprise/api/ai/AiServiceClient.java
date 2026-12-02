package com.autonomousenterprise.api.ai;

import com.autonomousenterprise.api.correlation.CorrelationIdFilter;
import com.autonomousenterprise.api.knowledge.api.KnowledgeRetrievalResult;
import java.io.InterruptedIOException;
import java.net.ConnectException;
import java.net.SocketTimeoutException;
import java.net.http.HttpTimeoutException;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

@Component
public class AiServiceClient {

	private static final int PAYLOAD_TOO_LARGE_STATUS = 413;
	private static final ParameterizedTypeReference<AiServiceEnvelope<AnalysisResponse>> RESPONSE_TYPE =
			new ParameterizedTypeReference<>() {
			};

	private final RestClient restClient;
	private final AiServiceProperties properties;

	public AiServiceClient(RestClient aiServiceRestClient, AiServiceProperties properties) {
		this.restClient = aiServiceRestClient;
		this.properties = properties;
	}

	public AnalysisResponse analyze(
			AnalysisRequest request,
			String correlationId,
			List<KnowledgeRetrievalResult> permittedSources) {
		if (!properties.enabled() || properties.token().length() < 32) {
			throw unavailable();
		}

		for (int attempt = 0; ; attempt++) {
			AiServiceEnvelope<AnalysisResponse> envelope;
			try {
				envelope = restClient.post()
						.uri("/internal/v1/analysis")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + properties.token())
						.header(CorrelationIdFilter.HEADER_NAME, correlationId)
						.contentType(MediaType.APPLICATION_JSON)
						.body(request)
						.retrieve()
						.body(RESPONSE_TYPE);
			}
			catch (ResourceAccessException exception) {
				if (isTimeout(exception)) {
					throw timeout();
				}
				if (isConnectionRefused(exception) && attempt < properties.maxRetries()) {
					pauseBeforeRetry();
					continue;
				}
				throw unavailable();
			}
			catch (RestClientResponseException exception) {
				int statusCode = exception.getStatusCode().value();
				if (statusCode == HttpStatus.GATEWAY_TIMEOUT.value()) {
					throw timeout();
				}
				if (statusCode == HttpStatus.BAD_GATEWAY.value()
						|| statusCode == HttpStatus.BAD_REQUEST.value()
						|| statusCode == PAYLOAD_TOO_LARGE_STATUS) {
					throw invalidResponse();
				}
				throw unavailable();
			}
			catch (RestClientException exception) {
				throw invalidResponse();
			}

			return validateResponse(envelope, request, correlationId, permittedSources);
		}
	}

	private AnalysisResponse validateResponse(
			AiServiceEnvelope<AnalysisResponse> envelope,
			AnalysisRequest request,
			String correlationId,
			List<KnowledgeRetrievalResult> permittedSources) {
		if (envelope == null
				|| envelope.data() == null
				|| envelope.meta() == null
				|| !Objects.equals(correlationId, envelope.meta().correlationId())) {
			throw invalidResponse();
		}

		AnalysisResponse response = envelope.data();
		if (!request.requestId().equals(response.requestId())
				|| !request.agentRunId().equals(response.agentRunId())
				|| response.recommendation() == null
				|| response.decisionReason() == null
				|| response.answer() == null
				|| response.answer().isBlank()
				|| response.answer().codePointCount(0, response.answer().length()) > 8000
				|| response.suggestions() == null
				|| response.suggestions().size() > 5
				|| response.sources() == null
				|| response.sources().size() > 20) {
			throw invalidResponse();
		}
		for (String suggestion : response.suggestions()) {
			if (suggestion == null
					|| suggestion.isBlank()
					|| suggestion.codePointCount(0, suggestion.length()) > 2000) {
				throw invalidResponse();
			}
		}
		if (response.recommendation() == AnalysisResponse.Recommendation.answer
				&& response.sources().isEmpty()) {
			throw invalidResponse();
		}
		validateCitations(response, permittedSources);
		return response;
	}

	public void validateCitations(
			AnalysisResponse response, List<KnowledgeRetrievalResult> permittedSources) {
		Map<UUID, KnowledgeRetrievalResult> sourceByChunk = new HashMap<>();
		for (KnowledgeRetrievalResult source : permittedSources) {
			if (source == null || source.chunkId() == null
					|| sourceByChunk.put(source.chunkId(), source) != null) {
				throw invalidResponse();
			}
		}
		Set<UUID> citedChunks = new HashSet<>();
		for (AnalysisCitation citation : response.sources()) {
			if (citation == null || citation.chunkId() == null
					|| !citedChunks.add(citation.chunkId())
					|| !matches(sourceByChunk.get(citation.chunkId()), citation)) {
				throw invalidResponse();
			}
		}
	}

	private boolean matches(KnowledgeRetrievalResult source, AnalysisCitation citation) {
		return source != null
				&& Objects.equals(source.documentId(), citation.documentId())
				&& Objects.equals(source.documentKey(), citation.documentKey())
				&& source.revision() == citation.revision()
				&& Objects.equals(source.title(), citation.title())
				&& Objects.equals(source.sourceReference(), citation.sourceReference())
				&& source.chunkNumber() == citation.chunkNumber();
	}

	private boolean isTimeout(Throwable exception) {
		for (Throwable cause = exception; cause != null; cause = cause.getCause()) {
			if (cause instanceof SocketTimeoutException
					|| cause instanceof HttpTimeoutException
					|| cause instanceof InterruptedIOException) {
				return true;
			}
		}
		return false;
	}

	private boolean isConnectionRefused(Throwable exception) {
		for (Throwable cause = exception; cause != null; cause = cause.getCause()) {
			if (cause instanceof ConnectException) {
				return true;
			}
		}
		return false;
	}

	private void pauseBeforeRetry() {
		try {
			Thread.sleep(100);
		}
		catch (InterruptedException exception) {
			Thread.currentThread().interrupt();
			throw unavailable();
		}
	}

	private AiServiceException unavailable() {
		return new AiServiceException(
				HttpStatus.SERVICE_UNAVAILABLE,
				"AI_SERVICE_UNAVAILABLE",
				"AI analysis is temporarily unavailable.");
	}

	private AiServiceException timeout() {
		return new AiServiceException(
				HttpStatus.GATEWAY_TIMEOUT,
				"AI_SERVICE_TIMEOUT",
				"AI analysis exceeded its execution deadline.");
	}

	private AiServiceException invalidResponse() {
		return new AiServiceException(
				HttpStatus.BAD_GATEWAY,
				"AI_SERVICE_INVALID_RESPONSE",
				"AI analysis returned an invalid response.");
	}
}
