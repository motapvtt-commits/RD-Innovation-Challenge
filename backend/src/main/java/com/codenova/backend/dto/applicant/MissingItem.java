package com.codenova.backend.dto.applicant;

import com.codenova.backend.llm.Coerce;
import jakarta.validation.constraints.NotBlank;

import java.util.Set;

/** A job requirement the candidate lacks, with how much it matters. */
public record MissingItem(@NotBlank String requirement, String type, String importance, String priority, String gapDetail) {

    public static final Set<String> IMPORTANCE = Set.of("required", "preferred");
    public static final Set<String> PRIORITIES = Set.of("high", "medium", "low");

    public MissingItem {
        requirement = requirement == null ? null : requirement.strip();
        type = Coerce.oneOf(type, HaveItem.TYPES, "skill");
        importance = Coerce.oneOf(importance, IMPORTANCE, "required");
        priority = Coerce.oneOf(priority, PRIORITIES, "medium");
        gapDetail = gapDetail == null ? "" : gapDetail.strip();
    }
}
