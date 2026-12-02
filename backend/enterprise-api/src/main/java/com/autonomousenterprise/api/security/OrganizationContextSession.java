package com.autonomousenterprise.api.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import java.util.UUID;
import org.springframework.stereotype.Component;

@Component
public class OrganizationContextSession {

	private static final String MEMBERSHIP_ID_ATTRIBUTE =
			OrganizationContextSession.class.getName() + ".selectedMembershipId";

	public void select(HttpServletRequest request, UUID membershipId) {
		request.getSession(true).setAttribute(MEMBERSHIP_ID_ATTRIBUTE, membershipId);
	}

	public UUID selectedMembershipId(HttpServletRequest request) {
		HttpSession session = request.getSession(false);
		if (session == null) {
			return null;
		}
		Object value = session.getAttribute(MEMBERSHIP_ID_ATTRIBUTE);
		if (value instanceof UUID membershipId) {
			return membershipId;
		}
		if (value != null) {
			session.removeAttribute(MEMBERSHIP_ID_ATTRIBUTE);
		}
		return null;
	}

	public void clear(HttpServletRequest request) {
		HttpSession session = request.getSession(false);
		if (session != null) {
			session.removeAttribute(MEMBERSHIP_ID_ATTRIBUTE);
		}
	}
}
