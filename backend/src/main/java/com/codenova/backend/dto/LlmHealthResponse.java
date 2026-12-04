package com.codenova.backend.dto;

/** Response of {@code GET /api/health/llm}; status is ok, unavailable or misconfigured. */
public record LlmHealthResponse(String status, String model, Long latencyMs) {
}
