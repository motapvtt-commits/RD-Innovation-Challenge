package com.codenova.backend.dto.profile;

import com.codenova.backend.llm.Coerce;
import jakarta.validation.constraints.NotBlank;

import java.util.Set;

/** A job requirement skill; importance is {@code required} (default) or {@code preferred}. */
public record JdSkill(@NotBlank String name, String category, String importance) {

    public static final Set<String> IMPORTANCE = Set.of("required", "preferred");

    public JdSkill {
        name = name == null ? null : name.strip();
        category = Coerce.oneOf(category, CvSkill.CATEGORIES, "other");
        importance = Coerce.oneOf(importance, IMPORTANCE, "required");
    }
}
