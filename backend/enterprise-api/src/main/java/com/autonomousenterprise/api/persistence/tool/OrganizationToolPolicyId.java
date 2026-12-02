package com.autonomousenterprise.api.persistence.tool;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.io.Serializable;
import java.util.Objects;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Embeddable
public class OrganizationToolPolicyId implements Serializable {

	@JdbcTypeCode(SqlTypes.BINARY)
	@Column(name = "organization_id", nullable = false, length = 16, columnDefinition = "BINARY(16)")
	private UUID organizationId;

	@JdbcTypeCode(SqlTypes.BINARY)
	@Column(name = "tool_definition_id", nullable = false, length = 16, columnDefinition = "BINARY(16)")
	private UUID toolDefinitionId;

	@Column(name = "policy_version", nullable = false)
	private int policyVersion;

	protected OrganizationToolPolicyId() {
	}

	public OrganizationToolPolicyId(UUID organizationId, UUID toolDefinitionId, int policyVersion) {
		this.organizationId = Objects.requireNonNull(organizationId);
		this.toolDefinitionId = Objects.requireNonNull(toolDefinitionId);
		if (policyVersion < 1) {
			throw new IllegalArgumentException("Policy version must be positive.");
		}
		this.policyVersion = policyVersion;
	}

	public UUID getOrganizationId() {
		return organizationId;
	}

	public UUID getToolDefinitionId() {
		return toolDefinitionId;
	}

	public int getPolicyVersion() {
		return policyVersion;
	}

	@Override
	public boolean equals(Object other) {
		if (this == other) {
			return true;
		}
		if (!(other instanceof OrganizationToolPolicyId that)) {
			return false;
		}
		return policyVersion == that.policyVersion
				&& organizationId.equals(that.organizationId)
				&& toolDefinitionId.equals(that.toolDefinitionId);
	}

	@Override
	public int hashCode() {
		return Objects.hash(organizationId, toolDefinitionId, policyVersion);
	}
}
