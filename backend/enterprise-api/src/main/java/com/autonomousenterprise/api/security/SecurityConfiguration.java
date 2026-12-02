package com.autonomousenterprise.api.security;

import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.access.intercept.AuthorizationFilter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.SavedRequestAwareAuthenticationSuccessHandler;

@Configuration(proxyBeanMethods = false)
public class SecurityConfiguration {

	@Bean
	SecurityFilterChain applicationSecurity(
			HttpSecurity http,
			OidcClientProperties oidcProperties,
			IdentityOidcUserService identityOidcUserService,
			OidcLoginFailureHandler oidcLoginFailureHandler,
			ApiSecurityErrorHandler apiSecurityErrorHandler,
			OrganizationContextService organizationContextService,
			OrganizationContextSession organizationContextSession,
			@Value("${enterprise.api.version}") String apiVersion) throws Exception {

		http
				.authorizeHttpRequests(authorize -> authorize
						.requestMatchers(
								"/actuator/health",
								"/actuator/health/**",
								"/api/v1/meta",
								"/api/v1/auth/csrf",
								"/api/v1/auth/login-failed",
								OidcClientConfiguration.AUTHORIZATION_PATH,
								OidcClientConfiguration.CALLBACK_PATH)
						.permitAll()
						.anyRequest().authenticated())
				.csrf(Customizer.withDefaults())
				.sessionManagement(session -> session
						.sessionCreationPolicy(SessionCreationPolicy.IF_REQUIRED)
						.sessionFixation(fixation -> fixation.migrateSession()))
				.exceptionHandling(exceptions -> exceptions
						.authenticationEntryPoint(apiSecurityErrorHandler)
						.accessDeniedHandler(apiSecurityErrorHandler))
				.headers(headers -> headers
						.cacheControl(cache -> cache.disable())
						.addHeaderWriter((request, response) -> {
							if (!response.containsHeader("Cache-Control")) {
								response.setHeader(
										"Cache-Control", "no-cache, no-store, max-age=0, must-revalidate");
							}
						}))
				.logout(logout -> logout
						.logoutUrl("/api/v1/auth/logout")
						.invalidateHttpSession(true)
						.clearAuthentication(true)
						.deleteCookies("JSESSIONID")
						.logoutSuccessHandler((request, response, authentication) ->
								response.setStatus(HttpServletResponse.SC_NO_CONTENT)));

		if (oidcProperties.isEnabled()) {
			var successHandler = new SavedRequestAwareAuthenticationSuccessHandler();
			successHandler.setDefaultTargetUrl("/api/v1/auth/session");
			successHandler.setAlwaysUseDefaultTargetUrl(true);
			http.oauth2Login(oauth2 -> oauth2
					.loginPage(OidcClientConfiguration.AUTHORIZATION_PATH)
					.userInfoEndpoint(userInfo -> userInfo.oidcUserService(identityOidcUserService))
					.successHandler(successHandler)
					.failureHandler(oidcLoginFailureHandler));
		}

		http.addFilterAfter(
				new OrganizationContextFilter(
						organizationContextService,
						organizationContextSession,
						apiSecurityErrorHandler,
						apiVersion),
				AuthorizationFilter.class);

		return http.build();
	}
}
