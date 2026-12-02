package com.autonomousenterprise.api.persistence.agent;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.io.Serializable;
import java.util.Objects;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Embeddable
public class OrganizationAgentConfigId implements Serializable {

	@JdbcTypeCode(SqlTypes.BINARY)
	@Column(name = "organization_id", nullable = false, length = 16, columnDefinition = "BINARY(16)")
	private UUID organizationId;

	@JdbcTypeCode(SqlTypes.BINARY)
	@Column(name = "agent_definition_id", nullable = false, length = 16, columnDefinition = "BINARY(16)")
	private UUID agentDefinitionId;

	@Column(name = "config_version", nullable = false)
	private int configVersion;

	protected OrganizationAgentConfigId() {
	}

	public OrganizationAgentConfigId(UUID organizationId, UUID agentDefinitionId, int configVersion) {
		this.organizationId = Objects.requireNonNull(organizationId);
		this.agentDefinitionId = Objects.requireNonNull(agentDefinitionId);
		if (configVersion < 1) {
			throw new IllegalArgumentException("Configuration version must be positive.");
		}
		this.configVersion = configVersion;
	}

	public UUID getOrganizationId() {
		return organizationId;
	}

	public UUID getAgentDefinitionId() {
		return agentDefinitionId;
	}

	public int getConfigVersion() {
		return configVersion;
	}

	@Override
	public boolean equals(Object other) {
		if (this == other) {
			return true;
		}
		if (!(other instanceof OrganizationAgentConfigId that)) {
			return false;
		}
		return configVersion == that.configVersion
				&& organizationId.equals(that.organizationId)
				&& agentDefinitionId.equals(that.agentDefinitionId);
	}

	@Override
	public int hashCode() {
		return Objects.hash(organizationId, agentDefinitionId, configVersion);
	}
}
