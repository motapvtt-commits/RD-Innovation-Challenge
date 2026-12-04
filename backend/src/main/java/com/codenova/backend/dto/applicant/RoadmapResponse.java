package com.codenova.backend.dto.applicant;

import com.codenova.backend.dto.Meta;

import java.util.List;

/** Endpoints 9 and 10: a week-by-week learning plan for an analysis's gaps. */
public record RoadmapResponse(String roadmapId, String analysisId, int timeframeWeeks, String timeframeLabel,
                              int hoursPerWeek, List<Phase> phases, String finalOutcome, Meta meta) {

    public RoadmapResponse {
        phases = phases == null ? List.of() : List.copyOf(phases);
    }
}
