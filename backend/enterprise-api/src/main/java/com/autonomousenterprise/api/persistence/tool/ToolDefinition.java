package com.autonomousenterprise.api.persistence.tool;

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
		name = "tool_definitions",
		uniqueConstraints = @UniqueConstraint(
				name = "uq_tool_definition_key_version",
				columnNames = { "tool_key", "version" }))
public class ToolDefinition {

	@Id
	@JdbcTypeCode(SqlTypes.BINARY)
	@Column(name = "tool_definition_id", nullable = false, updatable = false, length = 16,
			columnDefinition = "BINARY(16)")
	private UUID toolDefinitionId;

	@Column(name = "tool_key", nullable = false, updatable = false, length = 100)
	private String toolKey;

	@Column(name = "version", nullable = false, updatable = false, length = 64)
	private String version;

	@Enumerated(EnumType.STRING)
	@Column(name = "status", nullable = false, length = 16)
	private ToolDefinitionStatus status;

	@JdbcTypeCode(SqlTypes.JSON)
	@Column(name = "input_schema", nullable = false, columnDefinition = "JSON")
	private String inputSchema;

	@Column(name = "simulated_only", nullable = false)
	private boolean simulatedOnly;

	@Column(name = "created_at", nullable = false, updatable = false, columnDefinition = "DATETIME(6)")
	private Instant createdAt;

	@Column(name = "updated_at", nullable = false, columnDefinition = "DATETIME(6)")
	private Instant updatedAt;

	protected ToolDefinition() {
	}

	public UUID getToolDefinitionId() {
		return toolDefinitionId;
	}

	public String getToolKey() {
		return toolKey;
	}

	public String getVersion() {
		return version;
	}

	public ToolDefinitionStatus getStatus() {
		return status;
	}

	public String getInputSchema() {
		return inputSchema;
	}

	public boolean isSimulatedOnly() {
		return simulatedOnly;
	}
}
