package com.autonomousenterprise.api.support;

import com.autonomousenterprise.api.persistence.support.InvalidSupportRequestRequestException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

@Component
public class IdempotencyKeySupport {

	private static final Pattern VALID_KEY = Pattern.compile("[A-Za-z0-9._:-]{1,128}");

	public byte[] hashKey(String key) {
		if (key == null || !VALID_KEY.matcher(key).matches()) {
			throw new InvalidSupportRequestRequestException();
		}
		return digest(key.getBytes(StandardCharsets.US_ASCII));
	}

	public byte[] fingerprint(String... values) {
		MessageDigest digest = sha256();
		for (String value : values) {
			byte[] bytes = value.getBytes(StandardCharsets.UTF_8);
			digest.update(ByteBuffer.allocate(Integer.BYTES).putInt(bytes.length).array());
			digest.update(bytes);
		}
		return digest.digest();
	}

	public boolean matches(byte[] expected, byte[] actual) {
		return expected != null && actual != null && MessageDigest.isEqual(expected, actual);
	}

	private byte[] digest(byte[] value) {
		return sha256().digest(value);
	}

	private MessageDigest sha256() {
		try {
			return MessageDigest.getInstance("SHA-256");
		}
		catch (NoSuchAlgorithmException exception) {
			throw new IllegalStateException("SHA-256 is required by the Java runtime.", exception);
		}
	}
}
