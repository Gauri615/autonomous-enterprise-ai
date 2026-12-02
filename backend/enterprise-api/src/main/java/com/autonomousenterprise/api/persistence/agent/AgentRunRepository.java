package com.autonomousenterprise.api.persistence.agent;

import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AgentRunRepository extends JpaRepository<AgentRun, UUID> {

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("""
			select run
			from AgentRun run
			where run.organization.organizationId = :organizationId
				and run.requestedByMembershipId = :membershipId
				and run.idempotencyKeyHash = :keyHash
			""")
	Optional<AgentRun> findIdempotentForUpdate(
			@Param("organizationId") UUID organizationId,
			@Param("membershipId") UUID membershipId,
			@Param("keyHash") byte[] keyHash);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("""
			select run
			from AgentRun run
			where run.organization.organizationId = :organizationId
				and run.agentRunId = :agentRunId
				and run.requestId = :requestId
			""")
	Optional<AgentRun> findForUpdate(
			@Param("organizationId") UUID organizationId,
			@Param("requestId") UUID requestId,
			@Param("agentRunId") UUID agentRunId);

	Optional<AgentRun> findByOrganization_OrganizationIdAndRequestIdAndAgentRunId(
			UUID organizationId, UUID requestId, UUID agentRunId);

	@Query("""
			select run
			from AgentRun run
			where run.organization.organizationId = :organizationId
				and run.requestId = :requestId
				and run.status = :status
				and (
					:cursorAt is null
					or run.completedAt < :cursorAt
					or (run.completedAt = :cursorAt and run.agentRunId < :cursorId)
				)
			order by run.completedAt desc, run.agentRunId desc
			""")
	List<AgentRun> findCompletedPage(
			@Param("organizationId") UUID organizationId,
			@Param("requestId") UUID requestId,
			@Param("status") AgentRunStatus status,
			@Param("cursorAt") Instant cursorAt,
			@Param("cursorId") UUID cursorId,
			Pageable pageable);
}
