package com.autonomousenterprise.api.persistence.knowledge;

import com.autonomousenterprise.api.persistence.identity.GrantStatus;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface KnowledgeDocumentUserGrantRepository
		extends JpaRepository<KnowledgeDocumentUserGrant, UUID> {

	Optional<KnowledgeDocumentUserGrant>
			findByOrganization_OrganizationIdAndDocument_DocumentIdAndMembership_MembershipIdAndStatus(
					UUID organizationId, UUID documentId, UUID membershipId, GrantStatus status);

	Optional<KnowledgeDocumentUserGrant>
			findByOrganization_OrganizationIdAndDocument_DocumentIdAndDocumentUserGrantId(
					UUID organizationId, UUID documentId, UUID grantId);

	@Query("""
			select grant
			from KnowledgeDocumentUserGrant grant
			where grant.organization.organizationId = :organizationId
				and grant.document.documentId = :documentId
				and (
					:cursorAt is null
					or grant.grantedAt < :cursorAt
					or (grant.grantedAt = :cursorAt and grant.documentUserGrantId < :cursorId)
				)
			order by grant.grantedAt desc, grant.documentUserGrantId desc
			""")
	List<KnowledgeDocumentUserGrant> findPage(
			@Param("organizationId") UUID organizationId,
			@Param("documentId") UUID documentId,
			@Param("cursorAt") Instant cursorAt,
			@Param("cursorId") UUID cursorId,
			Pageable pageable);
}
