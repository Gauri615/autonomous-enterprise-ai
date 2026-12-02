package com.autonomousenterprise.api.ai;

import com.autonomousenterprise.api.agent.AgentRunPersistenceService;
import com.autonomousenterprise.api.agent.AgentRunStart;
import com.autonomousenterprise.api.agent.api.AgentRunOutcome;
import com.autonomousenterprise.api.knowledge.KnowledgeService;
import com.autonomousenterprise.api.knowledge.api.KnowledgeRetrievalRequest;
import com.autonomousenterprise.api.knowledge.api.KnowledgeRetrievalResult;
import com.autonomousenterprise.api.security.OrganizationContext;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;

@Service
public class SupportAnalysisService {

	private static final int MAX_RETRIEVAL_QUERY_LENGTH = 1000;
	private static final int MAX_QUESTION_LENGTH = 12000;

	private final KnowledgeService knowledgeService;
	private final AiServiceClient aiServiceClient;
	private final AgentRunPersistenceService runPersistenceService;

	public SupportAnalysisService(
			KnowledgeService knowledgeService,
			AiServiceClient aiServiceClient,
			AgentRunPersistenceService runPersistenceService) {
		this.knowledgeService = knowledgeService;
		this.aiServiceClient = aiServiceClient;
		this.runPersistenceService = runPersistenceService;
	}

	public AgentRunOutcome analyze(
			OrganizationContext context,
			UUID requestId,
			SupportAnalysisRequest options,
			String idempotencyKey,
			String correlationId) {
		AgentRunStart start = runPersistenceService.begin(
				context,
				requestId,
				options.includeTroubleshooting(),
				idempotencyKey,
				correlationId);
		if (start.isReplay()) {
			List<UUID> sourceIds = start.replayResult().sources().stream()
					.map(AnalysisCitation::chunkId)
					.toList();
			List<KnowledgeRetrievalResult> currentlyVisible =
					knowledgeService.retrieveVisibleChunks(context, sourceIds);
			aiServiceClient.validateCitations(start.replayResult(), currentlyVisible);
			return new AgentRunOutcome(
					requestId,
					start.agentRunId(),
					start.status(),
					start.configVersion(),
					start.replayResult(),
					start.resultMessageId(),
					start.startedAt(),
					start.completedAt());
		}
		try {
			String question = boundedQuestion(start.title(), start.description());
			List<KnowledgeRetrievalResult> sources = knowledgeService.retrieve(
					context,
					new KnowledgeRetrievalRequest(
							retrievalQuery(start.title(), start.description()),
							start.maxRetrievalResults()));
			AnalysisRequest request = new AnalysisRequest(
					start.requestId(),
					start.agentRunId(),
					"support_answer",
					question,
					options.includeTroubleshooting(),
					sources);
			AnalysisResponse response = aiServiceClient.analyze(request, correlationId, sources);
			List<KnowledgeRetrievalResult> currentlyVisible = knowledgeService.retrieveVisibleChunks(
					context,
					response.sources().stream().map(AnalysisCitation::chunkId).toList());
			aiServiceClient.validateCitations(response, currentlyVisible);
			return runPersistenceService.complete(
					context,
					requestId,
					start.agentRunId(),
					start.attemptNumber(),
					response,
					sources,
					currentlyVisible);
		}
		catch (RuntimeException failure) {
			try {
				runPersistenceService.fail(
						context,
						requestId,
						start.agentRunId(),
						start.attemptNumber(),
						"workflow_failed");
			}
			catch (RuntimeException persistenceFailure) {
				failure.addSuppressed(persistenceFailure);
			}
			throw failure;
		}
	}

	private String boundedQuestion(String title, String description) {
		String question = title + "\n" + description;
		return truncateCodePoints(question, MAX_QUESTION_LENGTH);
	}

	private String retrievalQuery(String title, String description) {
		String query = truncateCodePoints(
				title + " " + description, MAX_RETRIEVAL_QUERY_LENGTH);
		return query.trim();
	}

	private String truncateCodePoints(String value, int limit) {
		int codePointCount = value.codePointCount(0, value.length());
		return codePointCount <= limit
				? value
				: value.substring(0, value.offsetByCodePoints(0, limit));
	}
}
