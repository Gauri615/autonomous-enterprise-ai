package com.autonomousenterprise.api.persistence.tool;

import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "organization_tool_policies")
public class OrganizationToolPolicy {

	@EmbeddedId
	private OrganizationToolPolicyId id;

	@Column(name = "enabled", nullable = false)
	private boolean enabled;

	@Column(name = "approval_required", nullable = false)
	private boolean approvalRequired;

	@JdbcTypeCode(SqlTypes.BINARY)
	@Column(name = "configured_by_membership_id", length = 16, columnDefinition = "BINARY(16)")
	private UUID configuredByMembershipId;

	@Column(name = "created_at", nullable = false, updatable = false, columnDefinition = "DATETIME(6)")
	private Instant createdAt;

	protected OrganizationToolPolicy() {
	}

	public OrganizationToolPolicy(
			UUID organizationId,
			UUID toolDefinitionId,
			int policyVersion,
			boolean enabled,
			UUID configuredByMembershipId,
			Instant createdAt) {
		this.id = new OrganizationToolPolicyId(organizationId, toolDefinitionId, policyVersion);
		this.enabled = enabled;
		this.approvalRequired = true;
		this.configuredByMembershipId = configuredByMembershipId;
		this.createdAt = Objects.requireNonNull(createdAt);
	}

	public OrganizationToolPolicyId getId() {
		return id;
	}

	public boolean isEnabled() {
		return enabled;
	}

	public boolean isApprovalRequired() {
		return approvalRequired;
	}

	public UUID getConfiguredByMembershipId() {
		return configuredByMembershipId;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}
}
