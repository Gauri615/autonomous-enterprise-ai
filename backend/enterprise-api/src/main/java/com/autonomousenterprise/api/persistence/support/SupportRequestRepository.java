package com.autonomousenterprise.api.persistence.support;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;

public interface SupportRequestRepository extends JpaRepository<SupportRequest, UUID> {

	Optional<SupportRequest> findByOrganization_OrganizationIdAndRequestId(UUID organizationId, UUID requestId);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("""
			select request
			from SupportRequest request
			where request.organization.organizationId = :organizationId
				and request.requestId = :requestId
			""")
	Optional<SupportRequest> findForUpdate(
			@Param("organizationId") UUID organizationId,
			@Param("requestId") UUID requestId);

	Optional<SupportRequest>
			findByOrganization_OrganizationIdAndRequesterMembership_MembershipIdAndIdempotencyKeyHash(
					UUID organizationId, UUID requesterMembershipId, byte[] idempotencyKeyHash);

	@Query("""
			select request
			from SupportRequest request
			where request.organization.organizationId = :organizationId
				and (:requesterMembershipId is null
					or request.requesterMembership.membershipId = :requesterMembershipId)
				and (:status is null or request.status = :status)
				and (:cursorAt is null
					or request.createdAt < :cursorAt
					or (request.createdAt = :cursorAt and request.requestId < :cursorId))
			order by request.createdAt desc, request.requestId desc
			""")
	List<SupportRequest> findPage(
			@Param("organizationId") UUID organizationId,
			@Param("requesterMembershipId") UUID requesterMembershipId,
			@Param("status") SupportRequestStatus status,
			@Param("cursorAt") Instant cursorAt,
			@Param("cursorId") UUID cursorId,
			Pageable pageable);
}
