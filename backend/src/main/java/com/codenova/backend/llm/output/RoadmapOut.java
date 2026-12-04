package com.codenova.backend.llm.output;

import com.codenova.backend.dto.applicant.Phase;
import com.codenova.backend.llm.Coerce;
import jakarta.validation.Valid;

import java.util.List;

/** What the roadmap prompt returns (and what the template fallback produces). */
public record RoadmapOut(List<@Valid Phase> phases, String finalOutcome) {

    public RoadmapOut {
        phases = Coerce.list(phases);
        finalOutcome = finalOutcome == null ? "" : finalOutcome;
    }
}
