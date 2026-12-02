package com.autonomousenterprise.api.ai;

public record AiServiceEnvelope<T>(T data, AiServiceMeta meta) {
}
