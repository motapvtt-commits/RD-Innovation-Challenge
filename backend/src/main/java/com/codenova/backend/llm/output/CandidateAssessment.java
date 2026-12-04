package com.codenova.backend.llm.output;

import com.codenova.backend.llm.Coerce;
import jakarta.validation.constraints.NotBlank;

import java.util.List;

/** The model's view of one candidate; fitScore is clamped to 0–100. */
public record CandidateAssessment(@NotBlank String candidateId, Integer fitScore, List<String> strengths,
                                  List<String> weaknesses, String summary) {

    public CandidateAssessment {
        candidateId = candidateId == null ? null : candidateId.strip();
        fitScore = fitScore == null ? null : Math.max(0, Math.min(100, fitScore));
        strengths = Coerce.list(strengths);
        weaknesses = Coerce.list(weaknesses);
        summary = summary == null ? "" : summary.strip();
    }
}
