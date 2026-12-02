package com.autonomousenterprise.api.ai;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.security.GeneralSecurityException;
import java.security.KeyStore;
import java.security.cert.Certificate;
import java.security.cert.CertificateFactory;
import java.net.http.HttpClient;
import javax.net.ssl.SSLContext;
import javax.net.ssl.TrustManagerFactory;
import java.security.SecureRandom;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

@Configuration(proxyBeanMethods = false)
public class AiServiceConfiguration {

	@Bean
	RestClient aiServiceRestClient(RestClient.Builder builder, AiServiceProperties properties) {
		HttpClient.Builder clientBuilder = HttpClient.newBuilder()
				.connectTimeout(properties.connectTimeout());
		if (properties.trustCertificate() != null) {
			clientBuilder.sslContext(trustContext(properties.trustCertificate()));
		}
		HttpClient httpClient = clientBuilder.build();
		JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
		requestFactory.setReadTimeout(properties.readTimeout());
		return builder
				.baseUrl(properties.baseUrl().toString())
				.requestFactory(requestFactory)
				.build();
	}

	private SSLContext trustContext(java.nio.file.Path certificatePath) {
		try (InputStream input = Files.newInputStream(certificatePath)) {
			CertificateFactory certificateFactory = CertificateFactory.getInstance("X.509");
			var certificates = certificateFactory.generateCertificates(input);
			if (certificates.isEmpty()) {
				throw new IllegalStateException("AI service trust certificate file is empty.");
			}
			KeyStore trustStore = KeyStore.getInstance(KeyStore.getDefaultType());
			trustStore.load(null, null);
			int index = 0;
			for (Certificate certificate : certificates) {
				trustStore.setCertificateEntry("ai-service-" + index++, certificate);
			}
			TrustManagerFactory trustManagers = TrustManagerFactory.getInstance(
					TrustManagerFactory.getDefaultAlgorithm());
			trustManagers.init(trustStore);
			SSLContext sslContext = SSLContext.getInstance("TLS");
			sslContext.init(null, trustManagers.getTrustManagers(), new SecureRandom());
			return sslContext;
		}
		catch (IOException | GeneralSecurityException exception) {
			throw new IllegalStateException("AI service trust certificates could not be loaded.", exception);
		}
	}
}
