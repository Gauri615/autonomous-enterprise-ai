package com.autonomousenterprise.api.persistence.support;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RequestMessageRepository extends JpaRepository<RequestMessage, UUID> {

	boolean existsByOrganization_OrganizationIdAndSupportRequest_RequestIdAndMessageKind(
			UUID organizationId, UUID requestId, RequestMessageKind messageKind);

	Optional<RequestMessage>
			findByOrganization_OrganizationIdAndAuthorMembership_MembershipIdAndIdempotencyKeyHash(
					UUID organizationId, UUID authorMembershipId, byte[] idempotencyKeyHash);

	@Query("""
			select message
			from RequestMessage message
			where message.organization.organizationId = :organizationId
				and message.supportRequest.requestId = :requestId
				and (:messageKind is null or message.messageKind = :messageKind)
				and (:includeInternal = true or message.messageKind <> :internalNoteKind)
				and (:cursorAt is null
					or message.createdAt < :cursorAt
					or (message.createdAt = :cursorAt and message.messageId < :cursorId))
			order by message.createdAt desc, message.messageId desc
			""")
	List<RequestMessage> findPage(
			@Param("organizationId") UUID organizationId,
			@Param("requestId") UUID requestId,
			@Param("messageKind") RequestMessageKind messageKind,
			@Param("includeInternal") boolean includeInternal,
			@Param("internalNoteKind") RequestMessageKind internalNoteKind,
			@Param("cursorAt") Instant cursorAt,
			@Param("cursorId") UUID cursorId,
			Pageable pageable);
}
