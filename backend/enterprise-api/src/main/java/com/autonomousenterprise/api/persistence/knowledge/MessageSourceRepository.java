package com.autonomousenterprise.api.persistence.knowledge;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MessageSourceRepository extends JpaRepository<MessageSource, MessageSourceId> {

	List<MessageSource> findAllById_OrganizationIdAndId_MessageIdOrderBySourceRankAsc(
			UUID organizationId, UUID messageId);
}
