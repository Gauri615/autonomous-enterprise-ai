package com.autonomousenterprise.api.support;

import java.util.List;

public record SupportRequestPage<T>(List<T> data, String nextCursor) {
}
