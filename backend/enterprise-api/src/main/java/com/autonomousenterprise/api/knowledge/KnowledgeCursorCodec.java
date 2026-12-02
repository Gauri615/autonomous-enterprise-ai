package com.autonomousenterprise.api.knowledge;

import com.autonomousenterprise.api.security.OrganizationContext;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import java.util.UUID;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

@Component
public class KnowledgeCursorCodec {

	public String encode(OrganizationContext context, Instant createdAt, UUID documentId) {
		String payload = String.join("|",
				"v1",
				context.organizationId().toString(),
				context.membershipId().toString(),
				createdAt.toString(),
				documentId.toString());
		return Base64.getUrlEncoder().withoutPadding()
				.encodeToString(payload.getBytes(StandardCharsets.UTF_8));
	}

	public Position decode(String value, OrganizationContext context) {
		if (value == null) {
			return null;
		}
		if (value.length() > 512) {
			throw invalidCursor();
		}
		try {
			String payload = new String(Base64.getUrlDecoder().decode(value), StandardCharsets.UTF_8);
			String[] parts = payload.split("\\|", -1);
			if (parts.length != 5
					|| !parts[0].equals("v1")
					|| !parts[1].equals(context.organizationId().toString())
					|| !parts[2].equals(context.membershipId().toString())) {
				throw invalidCursor();
			}
			return new Position(Instant.parse(parts[3]), UUID.fromString(parts[4]));
		}
		catch (IllegalArgumentException exception) {
			throw invalidCursor();
		}
	}

	private ResponseStatusException invalidCursor() {
		return new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid knowledge cursor.");
	}

	public record Position(Instant createdAt, UUID documentId) {
	}
}
