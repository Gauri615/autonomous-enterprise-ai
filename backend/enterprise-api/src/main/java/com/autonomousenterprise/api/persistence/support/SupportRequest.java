package com.autonomousenterprise.api.persistence.support;

import com.autonomousenterprise.api.persistence.identity.AuditedUuidEntity;
import com.autonomousenterprise.api.persistence.identity.Organization;
import com.autonomousenterprise.api.persistence.identity.OrganizationMembership;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinColumns;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(
		name = "support_requests",
		uniqueConstraints = {
				@UniqueConstraint(
						name = "uq_support_request_org_id",
						columnNames = { "organization_id", "request_id" }),
				@UniqueConstraint(
						name = "uq_support_request_idempotency",
						columnNames = { "organization_id", "requester_membership_id", "idempotency_key_hash" })
		})
public class SupportRequest extends AuditedUuidEntity {

	@Id
	@JdbcTypeCode(SqlTypes.BINARY)
	@Column(name = "request_id", nullable = false, updatable = false, length = 16, columnDefinition = "BINARY(16)")
	private UUID requestId;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(
			name = "organization_id",
			nullable = false,
			updatable = false,
			columnDefinition = "BINARY(16)",
			foreignKey = @ForeignKey(name = "fk_support_request_organization"))
	private Organization organization;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumns(value = {
			@JoinColumn(
					name = "organization_id",
					referencedColumnName = "organization_id",
					insertable = false,
					updatable = false),
			@JoinColumn(
					name = "requester_membership_id",
					referencedColumnName = "membership_id",
					nullable = false,
					updatable = false,
					columnDefinition = "BINARY(16)")
	}, foreignKey = @ForeignKey(name = "fk_support_request_requester"))
	private OrganizationMembership requesterMembership;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumns(value = {
			@JoinColumn(
					name = "organization_id",
					referencedColumnName = "organization_id",
					insertable = false,
					updatable = false),
			@JoinColumn(
					name = "assigned_to_membership_id",
					referencedColumnName = "membership_id",
					columnDefinition = "BINARY(16)")
	}, foreignKey = @ForeignKey(name = "fk_support_request_assignee"))
	private OrganizationMembership assignedToMembership;

	@Column(name = "title", nullable = false, length = 255)
	private String title;

	@Column(name = "description", nullable = false, columnDefinition = "TEXT")
	private String description;

	@Enumerated(EnumType.STRING)
	@Column(name = "status", nullable = false, length = 32, columnDefinition = "VARCHAR(32)")
	private SupportRequestStatus status;

	@Column(name = "resolved_at", columnDefinition = "DATETIME(6)")
	private Instant resolvedAt;

	@Column(name = "idempotency_key_hash", nullable = false, length = 32, columnDefinition = "BINARY(32)")
	private byte[] idempotencyKeyHash;

	@Column(name = "request_fingerprint", nullable = false, length = 32, columnDefinition = "BINARY(32)")
	private byte[] requestFingerprint;

	@Version
	@Column(name = "row_version", nullable = false)
	private long rowVersion;

	protected SupportRequest() {
	}

	public SupportRequest(
			Organization organization,
			OrganizationMembership requesterMembership,
			String title,
			String description,
			byte[] idempotencyKeyHash,
			byte[] requestFingerprint) {
		this.requestId = UUID.randomUUID();
		this.organization = Objects.requireNonNull(organization, "Organization is required.");
		this.requesterMembership = requireSameOrganization(requesterMembership, organization, "Requester");
		this.title = requireText(title, "Title", 255);
		this.description = requireText(description, "Description", 12000);
		this.idempotencyKeyHash = requireDigest(idempotencyKeyHash, "Idempotency key hash");
		this.requestFingerprint = requireDigest(requestFingerprint, "Request fingerprint");
		this.status = SupportRequestStatus.OPEN;
	}

	public UUID getRequestId() {
		return requestId;
	}

	public Organization getOrganization() {
		return organization;
	}

	public OrganizationMembership getRequesterMembership() {
		return requesterMembership;
	}

	public OrganizationMembership getAssignedToMembership() {
		return assignedToMembership;
	}

	public String getTitle() {
		return title;
	}

	public String getDescription() {
		return description;
	}

	public SupportRequestStatus getStatus() {
		return status;
	}

	public Instant getResolvedAt() {
		return resolvedAt;
	}

	public byte[] getIdempotencyKeyHash() {
		return idempotencyKeyHash.clone();
	}

	public byte[] getRequestFingerprint() {
		return requestFingerprint.clone();
	}

	public long getRowVersion() {
		return rowVersion;
	}

	public void assignTo(OrganizationMembership assignee) {
		if (status == SupportRequestStatus.CLOSED) {
			throw new SupportRequestTransitionException();
		}
		assignedToMembership = assignee == null
				? null
				: requireSameOrganization(assignee, organization, "Assignee");
	}

	public void transitionTo(SupportRequestStatus target, Instant at) {
		Objects.requireNonNull(target, "Target status is required.");
		Objects.requireNonNull(at, "Transition time is required.");
		if (!status.canTransitionTo(target)) {
			throw new SupportRequestTransitionException();
		}
		status = target;
		resolvedAt = target.isResolved() ? at : null;
	}

	private static OrganizationMembership requireSameOrganization(
			OrganizationMembership membership, Organization organization, String label) {
		Objects.requireNonNull(membership, label + " membership is required.");
		if (!organization.getOrganizationId().equals(membership.getOrganization().getOrganizationId())) {
			throw new IllegalArgumentException(label + " membership must belong to the same organization.");
		}
		return membership;
	}

	private static String requireText(String value, String label, int maximumLength) {
		Objects.requireNonNull(value, label + " is required.");
		if (value.isBlank() || value.length() > maximumLength) {
			throw new IllegalArgumentException(label + " must contain 1-" + maximumLength + " characters.");
		}
		return value;
	}

	private static byte[] requireDigest(byte[] value, String label) {
		Objects.requireNonNull(value, label + " is required.");
		if (value.length != 32) {
			throw new IllegalArgumentException(label + " must be a SHA-256 digest.");
		}
		return value.clone();
	}
}
