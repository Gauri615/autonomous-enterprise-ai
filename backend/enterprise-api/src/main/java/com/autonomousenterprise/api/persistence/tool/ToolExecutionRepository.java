package com.autonomousenterprise.api.persistence.tool;

import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ToolExecutionRepository extends JpaRepository<ToolExecution, UUID> {

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("""
			select execution
			from ToolExecution execution
			where execution.organizationId = :organizationId
				and execution.approvalId = :approvalId
			""")
	Optional<ToolExecution> findForApprovalUpdate(
			@Param("organizationId") UUID organizationId,
			@Param("approvalId") UUID approvalId);

	Optional<ToolExecution> findByOrganizationIdAndApprovalId(UUID organizationId, UUID approvalId);

	Optional<ToolExecution> findByOrganizationIdAndExecutionId(UUID organizationId, UUID executionId);

	@Query("""
			select execution
			from ToolExecution execution
			where execution.organizationId = :organizationId
				and (
					:cursorAt is null
					or execution.startedAt < :cursorAt
					or (execution.startedAt = :cursorAt and execution.executionId < :cursorId)
				)
			order by execution.startedAt desc, execution.executionId desc
			""")
	List<ToolExecution> findHistoryPage(
			@Param("organizationId") UUID organizationId,
			@Param("cursorAt") Instant cursorAt,
			@Param("cursorId") UUID cursorId,
			Pageable pageable);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("""
			select execution
			from ToolExecution execution
			where execution.organizationId = :organizationId
				and execution.executedByMembershipId = :membershipId
				and execution.idempotencyKeyHash = :keyHash
			""")
	Optional<ToolExecution> findForActorIdempotencyUpdate(
			@Param("organizationId") UUID organizationId,
			@Param("membershipId") UUID membershipId,
			@Param("keyHash") byte[] keyHash);
}
