package com.autonomousenterprise.api.persistence.agent;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface OrganizationAgentConfigRepository
		extends JpaRepository<OrganizationAgentConfig, OrganizationAgentConfigId> {

	Optional<OrganizationAgentConfig>
			findTopById_OrganizationIdAndAgentDefinition_AgentDefinitionIdOrderById_ConfigVersionDesc(
					UUID organizationId, UUID agentDefinitionId);

	@Query("""
			select max(config.id.configVersion)
			from OrganizationAgentConfig config
			where config.id.organizationId = :organizationId
				and config.id.agentDefinitionId = :agentDefinitionId
			""")
	Integer findMaximumVersion(
			@Param("organizationId") UUID organizationId,
			@Param("agentDefinitionId") UUID agentDefinitionId);
}
