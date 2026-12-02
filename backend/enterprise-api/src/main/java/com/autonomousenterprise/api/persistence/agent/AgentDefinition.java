package com.autonomousenterprise.api.persistence.agent;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(
		name = "agent_definitions",
		uniqueConstraints = @UniqueConstraint(
				name = "uq_agent_definition_key_version",
				columnNames = { "agent_key", "version" }))
public class AgentDefinition {

	@Id
	@JdbcTypeCode(SqlTypes.BINARY)
	@Column(name = "agent_definition_id", nullable = false, updatable = false, length = 16,
			columnDefinition = "BINARY(16)")
	private UUID agentDefinitionId;

	@Column(name = "agent_key", nullable = false, updatable = false, length = 100)
	private String agentKey;

	@Column(name = "version", nullable = false, updatable = false, length = 64)
	private String version;

	@Enumerated(EnumType.STRING)
	@Column(name = "status", nullable = false, length = 16, columnDefinition = "VARCHAR(16)")
	private AgentDefinitionStatus status;

	@JdbcTypeCode(SqlTypes.JSON)
	@Column(name = "default_configuration", nullable = false, columnDefinition = "JSON")
	private String defaultConfiguration;

	@Column(name = "created_at", nullable = false, updatable = false, columnDefinition = "DATETIME(6)")
	private Instant createdAt;

	@Column(name = "updated_at", nullable = false, columnDefinition = "DATETIME(6)")
	private Instant updatedAt;

	protected AgentDefinition() {
	}

	public UUID getAgentDefinitionId() {
		return agentDefinitionId;
	}

	public String getAgentKey() {
		return agentKey;
	}

	public String getVersion() {
		return version;
	}

	public AgentDefinitionStatus getStatus() {
		return status;
	}

	public String getDefaultConfiguration() {
		return defaultConfiguration;
	}
}
