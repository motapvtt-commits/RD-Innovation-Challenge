package com.codenova.backend.llm.output;

/** A relation between two skills as the model named them; GraphService checks both ends and the type. */
public record Relation(String source, String target, String type) {
}
