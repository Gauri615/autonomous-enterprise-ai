package com.autonomousenterprise.api.knowledge;

import com.autonomousenterprise.api.persistence.knowledge.KnowledgeChunk;
import com.autonomousenterprise.api.security.OrganizationContext;
import java.util.List;

public interface KnowledgeCandidateRetriever {

	List<KnowledgeChunk> retrieveVisibleCandidates(OrganizationContext context, String query, int limit);
}
