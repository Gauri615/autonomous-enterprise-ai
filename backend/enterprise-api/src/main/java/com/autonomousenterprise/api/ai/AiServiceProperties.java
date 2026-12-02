package com.autonomousenterprise.api.ai;

import java.net.URI;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Objects;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties("enterprise.ai")
public record AiServiceProperties(
		@DefaultValue("false") boolean enabled,
		@DefaultValue("http://127.0.0.1:8090") URI baseUrl,
		@DefaultValue("") String token,
		@DefaultValue("1s") Duration connectTimeout,
		@DefaultValue("9s") Duration readTimeout,
		@DefaultValue("1") int maxRetries,
		@DefaultValue("") String trustCertificatePath) {

	public AiServiceProperties {
		Objects.requireNonNull(baseUrl, "AI service URL is required.");
		Objects.requireNonNull(connectTimeout, "AI service connection timeout is required.");
		Objects.requireNonNull(readTimeout, "AI service read timeout is required.");
		token = token == null ? "" : token;
		trustCertificatePath = trustCertificatePath == null ? "" : trustCertificatePath.trim();
		String scheme = baseUrl.getScheme();
		if (!("http".equalsIgnoreCase(scheme) || "https".equalsIgnoreCase(scheme))
				|| baseUrl.getHost() == null
				|| baseUrl.getUserInfo() != null
				|| baseUrl.getQuery() != null
				|| baseUrl.getFragment() != null
				|| (baseUrl.getPath() != null
						&& !baseUrl.getPath().isEmpty()
						&& !"/".equals(baseUrl.getPath()))) {
			throw new IllegalArgumentException("AI service URL must be an HTTP(S) origin without credentials.");
		}
		if (connectTimeout.isZero() || connectTimeout.isNegative()
				|| readTimeout.isZero() || readTimeout.isNegative()
				|| connectTimeout.plus(readTimeout).compareTo(Duration.ofSeconds(10)) > 0) {
			throw new IllegalArgumentException(
					"AI service timeouts must be positive and their sum must not exceed 10 seconds.");
		}
		if (maxRetries < 0 || maxRetries > 1) {
			throw new IllegalArgumentException("AI service retries must be between zero and one.");
		}
		if (enabled && token.length() < 32) {
			throw new IllegalArgumentException("AI_SERVICE_TOKEN must contain at least 32 characters.");
		}
		if (enabled
				&& "http".equalsIgnoreCase(scheme)
				&& !isLoopbackHost(baseUrl.getHost())) {
			throw new IllegalArgumentException("AI service connections outside loopback must use HTTPS.");
		}
		if (!trustCertificatePath.isEmpty() && !"https".equalsIgnoreCase(scheme)) {
			throw new IllegalArgumentException("A custom AI service trust certificate requires HTTPS.");
		}
	}

	@Override
	public String toString() {
		return "AiServiceProperties[enabled=" + enabled
				+ ", baseUrl=" + baseUrl
				+ ", token=[REDACTED]"
				+ ", connectTimeout=" + connectTimeout
				+ ", readTimeout=" + readTimeout
				+ ", maxRetries=" + maxRetries
				+ ", trustCertificatePath=" + (trustCertificatePath.isEmpty() ? "[default]" : "[configured]") + "]";
	}

	public Path trustCertificate() {
		return trustCertificatePath.isEmpty() ? null : Path.of(trustCertificatePath);
	}

	private static boolean isLoopbackHost(String host) {
		return "localhost".equalsIgnoreCase(host)
				|| "127.0.0.1".equals(host)
				|| "::1".equals(host)
				|| "[::1]".equals(host);
	}
}
