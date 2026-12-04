package com.codenova.backend.llm.output;

import com.codenova.backend.llm.Coerce;
import jakarta.validation.Valid;

import java.util.List;

/** What the candidate-evaluation prompt returns. */
public record EvaluationOut(List<@Valid CandidateAssessment> candidates, String recommendedCandidateId,
                            String recommendationReasoning, String comparisonNotes) {

    public EvaluationOut {
        candidates = Coerce.list(candidates);
        recommendedCandidateId = recommendedCandidateId == null ? "" : recommendedCandidateId.strip();
        recommendationReasoning = recommendationReasoning == null ? "" : recommendationReasoning.strip();
        comparisonNotes = comparisonNotes == null ? "" : comparisonNotes.strip();
    }
}
