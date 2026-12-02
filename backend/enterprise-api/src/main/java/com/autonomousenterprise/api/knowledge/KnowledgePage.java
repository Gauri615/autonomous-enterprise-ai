package com.autonomousenterprise.api.knowledge;

import java.util.List;

public record KnowledgePage<T>(List<T> data, String nextCursor) {
}
