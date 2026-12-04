package com.codenova.backend.dto.applicant;

import com.codenova.backend.llm.Coerce;

import java.util.Set;

/** A learning resource by name and kind; never a URL. */
public record Resource(String name, String type) {

    public static final Set<String> TYPES = Set.of("course", "documentation", "book", "project", "practice", "certification");

    public Resource {
        name = name == null ? "" : name.strip();
        type = Coerce.oneOf(type, TYPES, "practice");
    }
}
