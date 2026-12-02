package com.autonomousenterprise.api.persistence.support;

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
import jakarta.persistence.PreRemove;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(
		name = "request_messages",
		uniqueConstraints = {
				@UniqueConstraint(
						name = "uq_request_message_org_id",
						columnNames = { "organization_id", "message_id" }),
				@UniqueConstraint(
						name = "uq_request_message_idempotency",
						columnNames = { "organization_id", "author_membership_id", "idempotency_key_hash" })
		})
public class RequestMessage {

	@Id
	@JdbcTypeCode(SqlTypes.BINARY)
	@Column(name = "message_id", nullable = false, updatable = false, length = 16, columnDefinition = "BINARY(16)")
	private UUID messageId;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(
			name = "organization_id",
			nullable = false,
			updatable = false,
			columnDefinition = "BINARY(16)",
			foreignKey = @ForeignKey(name = "fk_request_message_organization"))
	private Organization organization;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumns(value = {
			@JoinColumn(
					name = "organization_id",
					referencedColumnName = "organization_id",
					insertable = false,
					updatable = false),
			@JoinColumn(
					name = "request_id",
					referencedColumnName = "request_id",
					nullable = false,
					updatable = false,
					columnDefinition = "BINARY(16)")
	}, foreignKey = @ForeignKey(name = "fk_request_message_request"))
	private SupportRequest supportRequest;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumns(value = {
			@JoinColumn(
					name = "organization_id",
					referencedColumnName = "organization_id",
					insertable = false,
					updatable = false),
			@JoinColumn(
					name = "author_membership_id",
					referencedColumnName = "membership_id",
					columnDefinition = "BINARY(16)")
	}, foreignKey = @ForeignKey(name = "fk_request_message_author"))
	private OrganizationMembership authorMembership;

	@Enumerated(EnumType.STRING)
	@Column(name = "author_kind", nullable = false, length = 16, columnDefinition = "VARCHAR(16)")
	private RequestMessageAuthorKind authorKind;

	@Enumerated(EnumType.STRING)
	@Column(name = "message_kind", nullable = false, length = 32, columnDefinition = "VARCHAR(32)")
	private RequestMessageKind messageKind;

	@Column(name = "body", nullable = false, columnDefinition = "TEXT")
	private String body;

	@Column(name = "created_at", nullable = false, updatable = false, columnDefinition = "DATETIME(6)")
	private Instant createdAt;

	@Column(name = "idempotency_key_hash", length = 32, columnDefinition = "BINARY(32)")
	private byte[] idempotencyKeyHash;

	@Column(name = "request_fingerprint", length = 32, columnDefinition = "BINARY(32)")
	private byte[] requestFingerprint;

	protected RequestMessage() {
	}

	public RequestMessage(
			Organization organization,
			SupportRequest supportRequest,
			OrganizationMembership authorMembership,
			RequestMessageAuthorKind authorKind,
			RequestMessageKind messageKind,
			String body,
			Instant createdAt,
			byte[] idempotencyKeyHash,
			byte[] requestFingerprint) {
		this.messageId = UUID.randomUUID();
		this.organization = Objects.requireNonNull(organization, "Organization is required.");
		this.supportRequest = requireSameOrganization(supportRequest, organization);
		this.authorKind = Objects.requireNonNull(authorKind, "Author kind is required.");
		this.authorMembership = requireAuthor(authorKind, authorMembership, organization);
		this.messageKind = Objects.requireNonNull(messageKind, "Message kind is required.");
		this.body = requireText(body);
		this.createdAt = Objects.requireNonNull(createdAt, "Creation time is required.");
		if ((idempotencyKeyHash == null) != (requestFingerprint == null)) {
			throw new IllegalArgumentException("Idempotency hash and request fingerprint must be supplied together.");
		}
		this.idempotencyKeyHash = idempotencyKeyHash == null ? null : requireDigest(idempotencyKeyHash);
		this.requestFingerprint = requestFingerprint == null ? null : requireDigest(requestFingerprint);
	}

	public UUID getMessageId() {
		return messageId;
	}

	public Organization getOrganization() {
		return organization;
	}

	public SupportRequest getSupportRequest() {
		return supportRequest;
	}

	public OrganizationMembership getAuthorMembership() {
		return authorMembership;
	}

	public RequestMessageAuthorKind getAuthorKind() {
		return authorKind;
	}

	public RequestMessageKind getMessageKind() {
		return messageKind;
	}

	public String getBody() {
		return body;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public byte[] getIdempotencyKeyHash() {
		return idempotencyKeyHash == null ? null : idempotencyKeyHash.clone();
	}

	public byte[] getRequestFingerprint() {
		return requestFingerprint == null ? null : requestFingerprint.clone();
	}

	@PreRemove
	private void rejectHardDelete() {
		throw new IllegalStateException("Request messages are append-only and cannot be hard-deleted.");
	}

	private static SupportRequest requireSameOrganization(SupportRequest request, Organization organization) {
		Objects.requireNonNull(request, "Support request is required.");
		if (!organization.getOrganizationId().equals(request.getOrganization().getOrganizationId())) {
			throw new IllegalArgumentException("Support request must belong to the same organization.");
		}
		return request;
	}

	private static OrganizationMembership requireAuthor(
			RequestMessageAuthorKind authorKind,
			OrganizationMembership author,
			Organization organization) {
		if (authorKind == RequestMessageAuthorKind.MEMBERSHIP) {
			Objects.requireNonNull(author, "Membership author is required.");
			if (!organization.getOrganizationId().equals(author.getOrganization().getOrganizationId())) {
				throw new IllegalArgumentException("Message author must belong to the same organization.");
			}
			return author;
		}
		if (author != null) {
			throw new IllegalArgumentException("System and AI messages cannot have a membership author.");
		}
		return null;
	}

	private static String requireText(String value) {
		Objects.requireNonNull(value, "Message body is required.");
		if (value.isBlank() || value.length() > 12000) {
			throw new IllegalArgumentException("Message body must contain 1-12000 characters.");
		}
		return value;
	}

	private static byte[] requireDigest(byte[] value) {
		Objects.requireNonNull(value, "Digest is required.");
		if (value.length != 32) {
			throw new IllegalArgumentException("Digest must be a SHA-256 digest.");
		}
		return value.clone();
	}
}
