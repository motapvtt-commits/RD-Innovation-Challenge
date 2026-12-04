package com.codenova.backend.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** The {@code llm.*} settings from application.yml; real values come from backend/.env. */
@ConfigurationProperties("llm")
public record LlmProperties(String chatUrl, String model, String apiKey, int timeoutSeconds,
                            int maxRetries, int maxConcurrency, int numCtx) {

    public LlmProperties {
        chatUrl = chatUrl == null ? "" : chatUrl.trim();
        apiKey = apiKey == null ? "" : apiKey.trim();
    }
}
