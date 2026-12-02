package com.autonomousenterprise.api.knowledge;

import com.autonomousenterprise.api.persistence.identity.GrantStatus;
import com.autonomousenterprise.api.persistence.identity.OrganizationMembershipStatus;
import com.autonomousenterprise.api.persistence.identity.RoleStatus;
import com.autonomousenterprise.api.persistence.knowledge.KnowledgeAccessMode;
import com.autonomousenterprise.api.persistence.knowledge.KnowledgeChunk;
import com.autonomousenterprise.api.persistence.knowledge.KnowledgeChunkRepository;
import com.autonomousenterprise.api.persistence.knowledge.KnowledgeDocumentStatus;
import com.autonomousenterprise.api.security.OrganizationContext;
import java.util.List;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;

@Component
public class MariaDbPhraseKnowledgeRetriever implements KnowledgeCandidateRetriever {

	private final KnowledgeChunkRepository chunkRepository;

	public MariaDbPhraseKnowledgeRetriever(KnowledgeChunkRepository chunkRepository) {
		this.chunkRepository = chunkRepository;
	}

	@Override
	public List<KnowledgeChunk> retrieveVisibleCandidates(
			OrganizationContext context, String query, int limit) {
		return chunkRepository.searchVisibleChunks(
				context.organizationId(),
				context.membershipId(),
				KnowledgeDocumentStatus.ACTIVE,
				KnowledgeAccessMode.ORGANIZATION_WIDE,
				GrantStatus.ACTIVE,
				GrantStatus.ACTIVE,
				RoleStatus.ACTIVE,
				OrganizationMembershipStatus.ACTIVE,
				query,
				PageRequest.of(0, limit));
	}
}
