package com.autonomousenterprise.api.persistence.tool;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ToolDefinitionRepository extends JpaRepository<ToolDefinition, UUID> {

	Optional<ToolDefinition> findByToolKeyAndVersionAndStatus(
			String toolKey, String version, ToolDefinitionStatus status);
}
