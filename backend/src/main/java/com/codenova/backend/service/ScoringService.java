package com.codenova.backend.service;

import org.springframework.stereotype.Component;

/** The weighted match score shared by the applicant and recruiter features. */
@Component
public class ScoringService {

    /** 100 × (0.55·required coverage + 0.15·preferred coverage + 0.20·experience + 0.10·education). */
    public double score(double reqCov, double prefCov, double exp, double edu) {
        return 100 * (0.55 * reqCov + 0.15 * prefCov + 0.20 * exp + 0.10 * edu);
    }

    public double experienceFactor(Double candidateYears, Double minYears) {
        if (minYears == null || minYears <= 0) {
            return 1.0;
        }
        if (candidateYears == null) {
            return 0.5;
        }
        return Math.min(1.0, candidateYears / minYears);
    }

    public double educationFactor(boolean hasRequirement, boolean matched) {
        if (!hasRequirement) {
            return 1.0;
        }
        return matched ? 1.0 : 0.5;
    }
}
