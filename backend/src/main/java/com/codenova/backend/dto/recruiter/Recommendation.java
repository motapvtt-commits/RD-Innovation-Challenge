package com.codenova.backend.dto.recruiter;

import java.util.List;

/** Always the rank-1 candidate; {@code whyNotRunnerUp} is built in code from the score, skill and experience gaps. */
public record Recommendation(String candidateId, String name, int finalScore, String reasoning, String runnerUpId,
                             List<String> whyNotRunnerUp, List<String> risks) {
}
