package com.codenova.backend.service;

import java.util.List;

/** Rule-based facts about one candidate against one JD, and the deterministic score they give. */
public record CandidateFacts(String candidateId, String name, double reqCov, double prefCov, double exp, double edu,
                             double deterministicScore, Double years, List<String> matchedRequired,
                             List<String> missingRequired, int requiredTotal) {
}
