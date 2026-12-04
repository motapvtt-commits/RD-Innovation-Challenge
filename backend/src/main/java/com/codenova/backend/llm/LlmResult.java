package com.codenova.backend.llm;

import com.codenova.backend.dto.Meta;

/** A validated LLM reply and how it was produced. */
public record LlmResult<T>(T value, Meta meta) {
}
