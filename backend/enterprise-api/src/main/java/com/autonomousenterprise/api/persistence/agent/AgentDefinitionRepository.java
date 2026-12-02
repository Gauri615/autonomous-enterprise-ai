package com.autonomousenterprise.api.persistence.agent;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AgentDefinitionRepository extends JpaRepository<AgentDefinition, UUID> {

	Optional<AgentDefinition> findByAgentKeyAndVersionAndStatus(
			String agentKey, String version, AgentDefinitionStatus status);
}
