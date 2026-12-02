package com.autonomousenterprise.api.persistence.agent;

import com.autonomousenterprise.api.persistence.identity.Organization;
import com.autonomousenterprise.api.persistence.identity.OrganizationMembership;
import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinColumns;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Objects;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "organization_agent_configs")
public class OrganizationAgentConfig {

	@EmbeddedId
	private OrganizationAgentConfigId id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(
			name = "organization_id",
			insertable = false,
			updatable = false,
			columnDefinition = "BINARY(16)",
			foreignKey = @ForeignKey(name = "fk_agent_config_organization"))
	private Organization organization;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(
			name = "agent_definition_id",
			insertable = false,
			updatable = false,
			columnDefinition = "BINARY(16)",
			foreignKey = @ForeignKey(name = "fk_agent_config_definition"))
	private AgentDefinition agentDefinition;

	@Column(name = "enabled", nullable = false)
	private boolean enabled;

	@JdbcTypeCode(SqlTypes.JSON)
	@Column(name = "overrides", columnDefinition = "JSON")
	private String overrides;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumns(value = {
			@JoinColumn(
					name = "organization_id",
					referencedColumnName = "organization_id",
					insertable = false,
					updatable = false),
			@JoinColumn(
					name = "configured_by_membership_id",
					referencedColumnName = "membership_id",
					columnDefinition = "BINARY(16)")
	}, foreignKey = @ForeignKey(name = "fk_agent_config_configurator"))
	private OrganizationMembership configuredBy;

	@Column(name = "created_at", nullable = false, updatable = false, columnDefinition = "DATETIME(6)")
	private Instant createdAt;

	protected OrganizationAgentConfig() {
	}

	public OrganizationAgentConfig(
			Organization organization,
			AgentDefinition agentDefinition,
			int configVersion,
			boolean enabled,
			String overrides,
			OrganizationMembership configuredBy,
			Instant createdAt) {
		this.organization = Objects.requireNonNull(organization);
		this.agentDefinition = Objects.requireNonNull(agentDefinition);
		this.id = new OrganizationAgentConfigId(
				organization.getOrganizationId(), agentDefinition.getAgentDefinitionId(), configVersion);
		if (configuredBy != null
				&& !organization.getOrganizationId().equals(
						configuredBy.getOrganization().getOrganizationId())) {
			throw new IllegalArgumentException("Configurator must belong to this organization.");
		}
		this.configuredBy = configuredBy;
		this.enabled = enabled;
		this.overrides = overrides;
		this.createdAt = Objects.requireNonNull(createdAt);
	}

	public OrganizationAgentConfigId getId() {
		return id;
	}

	public Organization getOrganization() {
		return organization;
	}

	public AgentDefinition getAgentDefinition() {
		return agentDefinition;
	}

	public boolean isEnabled() {
		return enabled;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public String getOverrides() {
		return overrides;
	}
}
