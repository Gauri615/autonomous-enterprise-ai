package com.autonomousenterprise.api.persistence.support;

import com.autonomousenterprise.api.security.OrganizationContext;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import java.util.UUID;
import org.springframework.stereotype.Component;

@Component
public class SupportRequestCursorCodec {

	public String encode(
			OrganizationContext context,
			String collection,
			UUID parentId,
			String filter,
			Instant createdAt,
			UUID recordId) {
		String payload = String.join("|",
				"v1",
				context.organizationId().toString(),
				context.identityPrincipalId().toString(),
				context.membershipId().toString(),
				collection,
				parentId == null ? "-" : parentId.toString(),
				filter,
				createdAt.toString(),
				recordId.toString());
		return Base64.getUrlEncoder().withoutPadding()
				.encodeToString(payload.getBytes(StandardCharsets.UTF_8));
	}

	public Position decode(
			String value,
			OrganizationContext context,
			String collection,
			UUID parentId,
			String filter) {
		if (value == null) {
			return null;
		}
		if (value.length() > 1024) {
			throw new InvalidSupportRequestRequestException();
		}
		try {
			String payload = new String(Base64.getUrlDecoder().decode(value), StandardCharsets.UTF_8);
			String[] parts = payload.split("\\|", -1);
			String expectedParent = parentId == null ? "-" : parentId.toString();
			if (parts.length != 9
					|| !parts[0].equals("v1")
					|| !parts[1].equals(context.organizationId().toString())
					|| !parts[2].equals(context.identityPrincipalId().toString())
					|| !parts[3].equals(context.membershipId().toString())
					|| !parts[4].equals(collection)
					|| !parts[5].equals(expectedParent)
					|| !parts[6].equals(filter)) {
				throw new InvalidSupportRequestRequestException();
			}
			return new Position(Instant.parse(parts[7]), UUID.fromString(parts[8]));
		}
		catch (IllegalArgumentException exception) {
			throw new InvalidSupportRequestRequestException();
		}
	}

	public record Position(Instant createdAt, UUID recordId) {
	}
}
