package com.codenova.backend.service;

import java.util.List;

/** A candidate's facts plus the AI score (null if none) and the blended final score. */
public record ScoredCandidate(CandidateFacts facts, Integer llmScore, int finalScore, List<String> strengths,
                              List<String> weaknesses, String summary) {
}
