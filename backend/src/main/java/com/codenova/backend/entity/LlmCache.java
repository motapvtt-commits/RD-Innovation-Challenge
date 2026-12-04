package com.codenova.backend.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

/** A validated LLM reply, keyed by SHA-256 of model, prompt version, system and user text. */
@Entity
@Table(name = "llm_cache")
public class LlmCache {

    @Id
    @Column(length = 64)
    private String cacheKey;

    @Column(nullable = false, length = 64)
    private String task;

    @Column(columnDefinition = "JSON", nullable = false)
    private String responseJson;

    @Column(nullable = false)
    private Instant createdAt = Instant.now();

    protected LlmCache() {
    }

    public LlmCache(String cacheKey, String task, String responseJson) {
        this.cacheKey = cacheKey;
        this.task = task;
        this.responseJson = responseJson;
    }

    public String getCacheKey() { return cacheKey; }
    public String getTask() { return task; }
    public String getResponseJson() { return responseJson; }
    public Instant getCreatedAt() { return createdAt; }
}
