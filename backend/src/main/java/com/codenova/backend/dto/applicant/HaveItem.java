package com.codenova.backend.dto.applicant;

import com.codenova.backend.llm.Coerce;
import jakarta.validation.constraints.NotBlank;

import java.util.Set;

/** A job requirement the candidate meets. */
public record HaveItem(@NotBlank String requirement, String type, String evidence, String strength) {

    public static final Set<String> TYPES = Set.of("skill", "experience", "education", "certification");
    public static final Set<String> STRENGTHS = Set.of("strong", "partial");

    public HaveItem {
        requirement = requirement == null ? null : requirement.strip();
        type = Coerce.oneOf(type, TYPES, "skill");
        evidence = evidence == null ? "" : evidence.strip();
        strength = Coerce.oneOf(strength, STRENGTHS, "partial");
    }
}
