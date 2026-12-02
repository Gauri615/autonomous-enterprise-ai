package com.autonomousenterprise.api.persistence.identity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.Objects;

@Entity
@Table(name = "permission_catalog")
public class PermissionCatalog {

	@Id
	@Column(name = "permission_key", nullable = false, updatable = false, length = 100)
	private String permissionKey;

	@Column(name = "description", nullable = false, length = 1000)
	private String description;

	@Enumerated(EnumType.STRING)
	@Column(name = "status", nullable = false, length = 16, columnDefinition = "VARCHAR(16)")
	private PermissionStatus status;

	protected PermissionCatalog() {
	}

	public PermissionCatalog(String permissionKey, String description) {
		this.permissionKey = requireBoundedAscii(permissionKey);
		this.description = Objects.requireNonNull(description, "Permission description is required.");
		if (description.isBlank() || description.length() > 1000) {
			throw new IllegalArgumentException("Permission description must contain 1-1000 characters.");
		}
		this.status = PermissionStatus.ACTIVE;
	}

	public String getPermissionKey() {
		return permissionKey;
	}

	public String getDescription() {
		return description;
	}

	public PermissionStatus getStatus() {
		return status;
	}

	public void transitionTo(PermissionStatus target) {
		Objects.requireNonNull(target, "Target status is required.");
		if (status == target) {
			throw new IllegalStateException("Permission status transition is not permitted.");
		}
		status = target;
	}

	private static String requireBoundedAscii(String value) {
		Objects.requireNonNull(value, "Permission key is required.");
		if (value.isBlank() || value.length() > 100
				|| value.chars().anyMatch(character -> character < 0x21 || character > 0x7e)) {
			throw new IllegalArgumentException("Permission key must contain 1-100 printable ASCII characters.");
		}
		return value;
	}
}
