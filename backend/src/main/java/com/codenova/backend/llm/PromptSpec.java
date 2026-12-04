package com.codenova.backend.llm;

import tools.jackson.databind.JsonNode;

/** A task's system prompt (rules included) and the JSON Schema sent as the model's output format. */
public record PromptSpec(Task task, String system, JsonNode schema) {
}
