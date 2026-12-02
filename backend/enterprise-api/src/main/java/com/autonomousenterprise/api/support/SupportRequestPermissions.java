package com.autonomousenterprise.api.support;

public final class SupportRequestPermissions {

	public static final String CREATE = "support-requests:create";
	public static final String READ_OWN = "support-requests:read:own";
	public static final String READ_ORGANIZATION = "support-requests:read:organization";
	public static final String UPDATE = "support-requests:update";
	public static final String ASSIGN = "support-requests:assign";
	public static final String CLOSE = "support-requests:close";
	public static final String READ_MESSAGES = "support-requests:messages:read";
	public static final String CREATE_MESSAGES = "support-requests:messages:create";
	public static final String ANALYZE = "support-requests:analysis:create";

	private SupportRequestPermissions() {
	}
}
