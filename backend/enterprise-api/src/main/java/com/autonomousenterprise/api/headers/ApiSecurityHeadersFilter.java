package com.autonomousenterprise.api.headers;

import com.autonomousenterprise.api.util.ApiPathMatcher;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 2)
public class ApiSecurityHeadersFilter extends OncePerRequestFilter {

	private static final String CONTENT_TYPE_OPTIONS_HEADER = "X-Content-Type-Options";
	private static final String FRAME_OPTIONS_HEADER = "X-Frame-Options";
	private static final String REFERRER_POLICY_HEADER = "Referrer-Policy";
	private static final String PERMISSIONS_POLICY_HEADER = "Permissions-Policy";
	private static final String CACHE_CONTROL_HEADER = "Cache-Control";

	@Override
	protected void doFilterInternal(
			HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
			throws ServletException, IOException {
		if (!ApiPathMatcher.isApiRequest(request)) {
			filterChain.doFilter(request, response);
			return;
		}

		setSecurityHeaders(response);
		try {
			filterChain.doFilter(request, response);
		}
		finally {
			if (!response.isCommitted()) {
				setSecurityHeaders(response);
			}
		}
	}

	private void setSecurityHeaders(HttpServletResponse response) {
		response.setHeader(CONTENT_TYPE_OPTIONS_HEADER, "nosniff");
		response.setHeader(FRAME_OPTIONS_HEADER, "DENY");
		response.setHeader(REFERRER_POLICY_HEADER, "strict-origin-when-cross-origin");
		response.setHeader(PERMISSIONS_POLICY_HEADER,
				"camera=(), microphone=(), geolocation=(), payment=(), usb=()");
		response.setHeader(CACHE_CONTROL_HEADER, "no-store");
	}
}
