package com.autonomousenterprise.api.persistence.identity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.util.Objects;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(
		name = "roles",
		uniqueConstraints = {
				@UniqueConstraint(name = "uq_role_org_role_key", columnNames = { "organization_id", "role_key" }),
				@UniqueConstraint(name = "uq_role_org_role_id", columnNames = { "organization_id", "role_id" })
		})
public class Role extends AuditedUuidEntity {

	@Id
	@JdbcTypeCode(SqlTypes.BINARY)
	@Column(name = "role_id", nullable = false, updatable = false, length = 16, columnDefinition = "BINARY(16)")
	private UUID roleId;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(
			name = "organization_id",
			nullable = false,
			updatable = false,
			columnDefinition = "BINARY(16)",
			foreignKey = @ForeignKey(name = "fk_role_organization"))
	private Organization organization;

	@Column(name = "role_key", nullable = false, length = 100, columnDefinition = "VARCHAR(100)")
	private String roleKey;

	@Column(name = "display_name", nullable = false, length = 255)
	private String displayName;

	@Column(name = "description", length = 1000)
	private String description;

	@Enumerated(EnumType.STRING)
	@Column(name = "status", nullable = false, length = 16, columnDefinition = "VARCHAR(16)")
	private RoleStatus status;

	protected Role() {
	}

	public Role(Organization organization, String roleKey, String displayName, String description) {
		this(UUID.randomUUID(), organization, roleKey, displayName, description);
	}

	public Role(UUID roleId, Organization organization, String roleKey, String displayName, String description) {
		this.roleId = Objects.requireNonNull(roleId, "Role ID is required.");
		this.organization = Objects.requireNonNull(organization, "Organization is required.");
		this.roleKey = requireBoundedAscii(roleKey, "Role key", 100);
		this.displayName = requireText(displayName, "Role display name", 255);
		this.description = description == null ? null : requireBoundedText(description, "Role description", 1000);
		this.status = RoleStatus.ACTIVE;
	}

	public UUID getRoleId() {
		return roleId;
	}

	public Organization getOrganization() {
		return organization;
	}

	public String getRoleKey() {
		return roleKey;
	}

	public String getDisplayName() {
		return displayName;
	}

	public String getDescription() {
		return description;
	}

	public RoleStatus getStatus() {
		return status;
	}

	public void transitionTo(RoleStatus target) {
		Objects.requireNonNull(target, "Target status is required.");
		if (status == target) {
			throw new IllegalStateException("Role status transition is not permitted.");
		}
		status = target;
	}

	@PrePersist
	private void ensureRoleId() {
		if (roleId == null) {
			roleId = UUID.randomUUID();
		}
	}

	private static String requireBoundedAscii(String value, String label, int maximumLength) {
		Objects.requireNonNull(value, label + " is required.");
		if (value.isBlank() || value.length() > maximumLength
				|| value.chars().anyMatch(character -> character < 0x21 || character > 0x7e)) {
			throw new IllegalArgumentException(label + " must contain 1-" + maximumLength + " printable ASCII characters.");
		}
		return value;
	}

	private static String requireText(String value, String label, int maximumLength) {
		Objects.requireNonNull(value, label + " is required.");
		if (value.isBlank() || value.length() > maximumLength) {
			throw new IllegalArgumentException(label + " must contain 1-" + maximumLength + " characters.");
		}
		return value;
	}

	private static String requireBoundedText(String value, String label, int maximumLength) {
		if (value.length() > maximumLength) {
			throw new IllegalArgumentException(label + " must contain at most " + maximumLength + " characters.");
		}
		return value;
	}
}
