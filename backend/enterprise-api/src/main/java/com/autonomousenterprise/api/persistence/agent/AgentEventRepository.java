package com.autonomousenterprise.api.persistence.agent;

import java.util.Collection;
import java.time.Instant;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AgentEventRepository extends JpaRepository<AgentEvent, AgentEventId> {

	@Query("""
			select coalesce(max(event.id.sequenceNumber), 0)
			from AgentEvent event
			where event.id.organizationId = :organizationId
				and event.id.agentRunId = :agentRunId
			""")
	int findMaximumSequence(
			@Param("organizationId") UUID organizationId,
			@Param("agentRunId") UUID agentRunId);

	long countById_OrganizationIdAndId_AgentRunIdAndEventTypeIn(
			UUID organizationId, UUID agentRunId, Collection<String> eventTypes);

	@Query("""
			select max(event.occurredAt)
			from AgentEvent event
			where event.id.organizationId = :organizationId
				and event.id.agentRunId = :agentRunId
				and event.eventType in :eventTypes
			""")
	Instant findLatestAttemptStart(
			@Param("organizationId") UUID organizationId,
			@Param("agentRunId") UUID agentRunId,
			@Param("eventTypes") Collection<String> eventTypes);
}
