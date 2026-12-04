package com.codenova.backend.dto.profile;

import com.codenova.backend.llm.Coerce;
import jakarta.validation.constraints.NotBlank;

import java.util.Set;

/** A skill found in a CV. Unknown categories become {@code other}; years are clamped to 0–50. */
public record CvSkill(@NotBlank String name, String category, Double years, String evidence) {

    public static final Set<String> CATEGORIES = Set.of(
            "language", "framework", "tool", "cloud", "database", "methodology", "soft_skill", "domain", "other");

    public CvSkill {
        name = name == null ? null : name.strip();
        category = Coerce.oneOf(category, CATEGORIES, "other");
        years = Coerce.clamp(years, 0, 50);
        evidence = evidence == null ? "" : evidence.strip();
    }
}
