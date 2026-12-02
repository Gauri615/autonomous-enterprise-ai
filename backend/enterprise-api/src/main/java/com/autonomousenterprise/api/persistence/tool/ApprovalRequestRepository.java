package com.autonomousenterprise.api.persistence.tool;

import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.Collection;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ApprovalRequestRepository extends JpaRepository<ApprovalRequest, UUID> {

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("""
			select approval
			from ApprovalRequest approval
			where approval.organizationId = :organizationId
				and approval.requestedByMembershipId = :membershipId
				and approval.idempotencyKeyHash = :keyHash
			""")
	Optional<ApprovalRequest> findIdempotentForUpdate(
			@Param("organizationId") UUID organizationId,
			@Param("membershipId") UUID membershipId,
			@Param("keyHash") byte[] keyHash);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("""
			select approval
			from ApprovalRequest approval
			where approval.organizationId = :organizationId
				and approval.requestId = :requestId
				and approval.approvalId = :approvalId
			""")
	Optional<ApprovalRequest> findForUpdate(
			@Param("organizationId") UUID organizationId,
			@Param("requestId") UUID requestId,
			@Param("approvalId") UUID approvalId);

	@Query("""
			select approval
			from ApprovalRequest approval
			where approval.organizationId = :organizationId
				and approval.requestId = :requestId
				and approval.status = :status
			""")
	List<ApprovalRequest> findByRequestAndStatus(
			@Param("organizationId") UUID organizationId,
			@Param("requestId") UUID requestId,
			@Param("status") ApprovalStatus status);

	Optional<ApprovalRequest> findByOrganizationIdAndApprovalId(UUID organizationId, UUID approvalId);

	List<ApprovalRequest> findAllByOrganizationIdAndApprovalIdIn(
			UUID organizationId, Collection<UUID> approvalIds);

	@Query("""
			select approval
			from ApprovalRequest approval
			where approval.organizationId = :organizationId
				and (:status is null or approval.status = :status)
				and (:includeExpired = true or approval.expiresAt > :now)
			order by approval.requestedAt desc, approval.approvalId desc
			""")
	List<ApprovalRequest> findByOrganizationAndStatus(
			@Param("organizationId") UUID organizationId,
			@Param("status") ApprovalStatus status,
			@Param("includeExpired") boolean includeExpired,
			@Param("now") java.time.Instant now,
			Pageable pageable);
}
