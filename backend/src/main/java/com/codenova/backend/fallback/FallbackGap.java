package com.codenova.backend.fallback;

import com.codenova.backend.dto.applicant.HaveItem;
import com.codenova.backend.dto.applicant.MissingItem;
import com.codenova.backend.dto.profile.CvProfile;
import com.codenova.backend.dto.profile.CvSkill;
import com.codenova.backend.dto.profile.JdProfile;
import com.codenova.backend.dto.profile.JdSkill;
import com.codenova.backend.llm.output.GapAnalysisOut;
import com.codenova.backend.service.SkillMatcher;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/** Rule-based gap analysis: each JD skill is "have" if the CV shows it, otherwise "missing". */
@Component
public class FallbackGap {

    static final String MENTIONED = "Mentioned in the CV";

    private final SkillMatcher matcher;

    public FallbackGap(SkillMatcher matcher) {
        this.matcher = matcher;
    }

    public GapAnalysisOut analyze(CvProfile cv, String cvText, JdProfile jd) {
        List<HaveItem> have = new ArrayList<>();
        List<MissingItem> missing = new ArrayList<>();
        int required = 0;
        int requiredMatched = 0;
        for (JdSkill skill : jd.skills()) {
            boolean isRequired = "required".equals(skill.importance());
            required += isRequired ? 1 : 0;
            if (matcher.has(cv, cvText, skill.name())) {
                have.add(matched(cv, skill));
                requiredMatched += isRequired ? 1 : 0;
            } else {
                missing.add(notFound(skill));
            }
        }
        String summary = "Rule-based comparison: matches " + requiredMatched + " of " + required + " required skills.";
        return new GapAnalysisOut(summary, have, missing);
    }

    /** A "have" item for a JD skill the CV shows, with the CV's own evidence when it has some. */
    public HaveItem matched(CvProfile cv, JdSkill skill) {
        String evidence = matcher.findSkill(cv, skill.name()).map(CvSkill::evidence)
                .filter(e -> !e.isBlank()).orElse(MENTIONED);
        return new HaveItem(skill.name(), "skill", evidence, "strong");
    }

    /** A "missing" item for a JD skill the CV does not show. */
    public MissingItem notFound(JdSkill skill) {
        return new MissingItem(skill.name(), "skill", skill.importance(), priorityFor(skill), "Not found in the CV");
    }

    /** {@code high} for required skills, {@code medium} for preferred ones. */
    public static String priorityFor(JdSkill skill) {
        return "required".equals(skill.importance()) ? "high" : "medium";
    }
}
