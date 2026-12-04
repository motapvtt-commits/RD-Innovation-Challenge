package com.codenova.backend.service;

import com.codenova.backend.dto.profile.CvProfile;
import com.codenova.backend.dto.profile.JdProfile;
import com.codenova.backend.dto.profile.JdSkill;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** The weighted match score shared by the applicant and recruiter features, and the candidate ranking. */
@Component
public class ScoringService {

    /** Final score desc, then required coverage desc, then years desc (unknown = 0), then candidate id asc. */
    public static final Comparator<ScoredCandidate> RANKING = Comparator
            .comparingInt(ScoredCandidate::finalScore).reversed()
            .thenComparing(Comparator.comparingDouble((ScoredCandidate s) -> s.facts().reqCov()).reversed())
            .thenComparing(Comparator.comparingDouble((ScoredCandidate s) -> s.facts().years() == null ? 0 : s.facts().years()).reversed())
            .thenComparing(s -> s.facts().candidateId());

    private final SkillMatcher matcher;

    public ScoringService(SkillMatcher matcher) {
        this.matcher = matcher;
    }

    /**
     * Whether the CV is in the job's field, so its years of experience count: it shows one of the JD's technical
     * skills, or one of its skills shares a technical domain with them. Soft skills such as communication say nothing
     * about the field and are ignored. A JD without technical skills puts every CV in the field.
     */
    public boolean inField(CvProfile cv, String cvText, JdProfile jd) {
        List<String> names = jd.skills().stream()
                .filter(s -> !"soft_skill".equals(s.category()) && !matcher.isSoftSkill(s.name()))
                .map(JdSkill::name).toList();
        return names.isEmpty() || names.stream().anyMatch(n -> matcher.has(cv, cvText, n)) || matcher.sharesDomain(cv, names);
    }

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

    public CandidateFacts facts(String candidateId, String name, CvProfile cv, String cvText, JdProfile jd) {
        List<String> matchedRequired = new ArrayList<>();
        List<String> missingRequired = new ArrayList<>();
        int preferred = 0;
        int preferredMatched = 0;
        for (JdSkill skill : jd.skills()) {
            boolean has = matcher.has(cv, cvText, skill.name());
            if ("required".equals(skill.importance())) {
                (has ? matchedRequired : missingRequired).add(skill.name());
            } else {
                preferred++;
                preferredMatched += has ? 1 : 0;
            }
        }
        int requiredTotal = matchedRequired.size() + missingRequired.size();
        double reqCov = (double) matchedRequired.size() / Math.max(1, requiredTotal);
        double prefCov = (double) preferredMatched / Math.max(1, preferred);
        double exp = inField(cv, cvText, jd) ? experienceFactor(cv.totalYearsExperience(), jd.minYearsExperience()) : 0;
        double edu = educationFactor(!jd.educationRequirements().isEmpty(), !cv.education().isEmpty());
        double det = Math.round(score(reqCov, prefCov, exp, edu) * 10) / 10.0;
        return new CandidateFacts(candidateId, name, reqCov, prefCov, exp, edu, det, cv.totalYearsExperience(),
                List.copyOf(matchedRequired), List.copyOf(missingRequired), requiredTotal);
    }

    /** round(0.6·deterministic + 0.4·AI), or round(deterministic) when there is no AI score. */
    public int finalScore(double deterministic, Integer llmScore) {
        if (llmScore == null) {
            return (int) Math.round(deterministic);
        }
        return (int) Math.round(0.6 * deterministic + 0.4 * llmScore);
    }
}
