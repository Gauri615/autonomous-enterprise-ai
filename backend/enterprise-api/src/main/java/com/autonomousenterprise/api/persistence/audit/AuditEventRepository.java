package com.autonomousenterprise.api.persistence.audit;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AuditEventRepository extends JpaRepository<AuditEvent, UUID> {

	@Query("""
			select event from AuditEvent event
			where event.organization.organizationId = :organizationId
				and (
					:cursorOccurredAt is null
					or event.occurredAt < :cursorOccurredAt
					or (event.occurredAt = :cursorOccurredAt and event.auditEventId < :cursorEventId)
				)
			order by event.occurredAt desc, event.auditEventId desc
			""")
	List<AuditEvent> findPage(
			@Param("organizationId") UUID organizationId,
			@Param("cursorOccurredAt") Instant cursorOccurredAt,
			@Param("cursorEventId") UUID cursorEventId,
			Pageable pageable);

	Optional<AuditEvent> findByOrganization_OrganizationIdAndAuditEventId(
			UUID organizationId, UUID auditEventId);
}
