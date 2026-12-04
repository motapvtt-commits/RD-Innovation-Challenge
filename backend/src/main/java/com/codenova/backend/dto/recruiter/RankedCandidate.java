package com.codenova.backend.dto.recruiter;

import java.util.List;

/** One candidate's place in the ranking; {@code llmScore} is null when the AI gave no score. */
public record RankedCandidate(int rank, String candidateId, String name, int finalScore, double deterministicScore,
                              Integer llmScore, int requiredMatched, int requiredTotal, Double years,
                              List<String> matchedRequired, List<String> missingRequired,
                              List<String> strengths, List<String> weaknesses, String summary) {
}
