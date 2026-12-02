package com.autonomousenterprise.api.persistence.agent;

import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinColumns;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PreRemove;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Objects;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "agent_events")
public class AgentEvent {

	@EmbeddedId
	private AgentEventId id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumns(value = {
			@JoinColumn(
					name = "organization_id",
					referencedColumnName = "organization_id",
					insertable = false,
					updatable = false),
			@JoinColumn(
					name = "agent_run_id",
					referencedColumnName = "agent_run_id",
					insertable = false,
					updatable = false,
					columnDefinition = "BINARY(16)")
	}, foreignKey = @ForeignKey(name = "fk_agent_event_run"))
	private AgentRun agentRun;

	@Column(name = "event_type", nullable = false, length = 48)
	private String eventType;

	@Column(name = "outcome", length = 32)
	private String outcome;

	@Column(name = "duration_ms")
	private Long durationMs;

	@JdbcTypeCode(SqlTypes.JSON)
	@Column(name = "metadata", columnDefinition = "JSON")
	private String metadata;

	@Column(name = "occurred_at", nullable = false, updatable = false, columnDefinition = "DATETIME(6)")
	private Instant occurredAt;

	protected AgentEvent() {
	}

	public AgentEvent(
			AgentRun agentRun,
			int sequenceNumber,
			String eventType,
			String outcome,
			Long durationMs,
			String metadata,
			Instant occurredAt) {
		this.agentRun = Objects.requireNonNull(agentRun);
		this.id = new AgentEventId(
				agentRun.getOrganizationId(), agentRun.getAgentRunId(), sequenceNumber);
		if (eventType == null || eventType.isBlank() || eventType.length() > 48) {
			throw new IllegalArgumentException("Event type must contain 1-48 characters.");
		}
		this.eventType = eventType;
		this.outcome = outcome;
		this.durationMs = durationMs;
		this.metadata = metadata;
		this.occurredAt = Objects.requireNonNull(occurredAt);
	}

	@PreRemove
	private void rejectHardDelete() {
		throw new IllegalStateException("Agent events are append-only and cannot be hard-deleted.");
	}
}
