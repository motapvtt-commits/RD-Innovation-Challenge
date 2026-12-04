package com.codenova.backend.service;

import com.codenova.backend.dto.profile.CvProfile;
import com.codenova.backend.dto.profile.CvSkill;
import com.codenova.backend.dto.profile.Education;
import com.codenova.backend.dto.profile.JdProfile;
import com.codenova.backend.dto.profile.JdSkill;
import com.codenova.backend.fallback.SkillDictionary;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class ScoringServiceTest {

    private final ScoringService scoring = new ScoringService(new SkillMatcher(new SkillDictionary()));

    @Test
    void perfectScore() {
        assertThat(scoring.score(1, 1, 1, 1)).isCloseTo(100.0, within(1e-9));
    }

    @Test
    void weightedScore() {
        assertThat(scoring.score(0.75, 0.5, 0.8, 1.0)).isCloseTo(74.75, within(1e-9));
    }

    @Test
    void experienceFactor() {
        assertThat(scoring.experienceFactor(null, 5.0)).isEqualTo(0.5);
        assertThat(scoring.experienceFactor(4.0, 5.0)).isCloseTo(0.8, within(1e-9));
        assertThat(scoring.experienceFactor(6.0, 5.0)).isEqualTo(1.0);
        assertThat(scoring.experienceFactor(3.0, null)).isEqualTo(1.0);
        assertThat(scoring.experienceFactor(null, 0.0)).isEqualTo(1.0);
    }

    @Test
    void educationFactor() {
        assertThat(scoring.educationFactor(false, false)).isEqualTo(1.0);
        assertThat(scoring.educationFactor(true, false)).isEqualTo(0.5);
        assertThat(scoring.educationFactor(true, true)).isEqualTo(1.0);
    }

    @Test
    void finalScoreBlend() {
        assertThat(scoring.finalScore(80.5, 85)).isEqualTo(82);
        assertThat(scoring.finalScore(62.7, null)).isEqualTo(63);
    }

    @Test
    void factsComputesCoverageAndRoundsScore() {
        JdProfile jd = new JdProfile("Role", "senior", null, 5.0,
                List.of(new JdSkill("Python", "language", "required"), new JdSkill("Java", "language", "required"),
                        new JdSkill("AWS", "cloud", "required"), new JdSkill("Docker", "tool", "preferred")),
                List.of(), List.of("BSc Computer Science"), List.of());
        CvProfile cv = new CvProfile("B", null, 4.0,
                List.of(new CvSkill("Python", "language", null, ""), new CvSkill("Java", "language", null, "")),
                List.of(), List.of(), List.of(), "");

        CandidateFacts facts = scoring.facts("doc_b", "B", cv, "Also used Docker at work.", jd);

        assertThat(facts.reqCov()).isCloseTo(2.0 / 3, within(1e-9));
        assertThat(facts.prefCov()).isEqualTo(1.0);
        assertThat(facts.exp()).isCloseTo(0.8, within(1e-9));
        assertThat(facts.edu()).isEqualTo(0.5);
        assertThat(facts.matchedRequired()).containsExactly("Python", "Java");
        assertThat(facts.missingRequired()).containsExactly("AWS");
        assertThat(facts.requiredTotal()).isEqualTo(3);
        assertThat(facts.years()).isEqualTo(4.0);
        // 100 * (0.55*2/3 + 0.15*1 + 0.2*0.8 + 0.1*0.5) = 72.67 -> 72.7
        assertThat(facts.deterministicScore()).isEqualTo(72.7);
    }

    @Test
    void educationCountsWhenCvHasAny() {
        JdProfile jd = new JdProfile("Role", "mid", null, null, List.of(), List.of(), List.of("Degree"), List.of());
        CvProfile cv = new CvProfile(null, null, null, List.of(), List.of(),
                List.of(new Education("BSc", "CS", null, null)), List.of(), "");

        assertThat(scoring.facts("doc_a", "A", cv, "", jd).edu()).isEqualTo(1.0);
    }

    private static final JdProfile BACKEND_JD = new JdProfile("Role", "senior", null, 5.0,
            List.of(new JdSkill("Java", "language", "required"), new JdSkill("AWS", "cloud", "required"),
                    new JdSkill("Communication", "soft_skill", "preferred")),
            List.of(), List.of(), List.of());

    private static CvProfile cvWith(double years, String... skills) {
        return new CvProfile("X", null, years,
                java.util.Arrays.stream(skills).map(s -> new CvSkill(s, "other", null, "")).toList(),
                List.of(), List.of(), List.of(), "");
    }

    @Test
    void experienceOutsideTheFieldDoesNotCount() {
        CandidateFacts chef = scoring.facts("doc_c", "Chef", cvWith(7, "Chocolate tempering", "Menu costing"),
                "Pastry chef for seven years.", BACKEND_JD);

        assertThat(chef.exp()).isZero();
        assertThat(chef.deterministicScore()).isEqualTo(10.0);
    }

    @Test
    void doughRestDoesNotPutAChefInTheField() {
        JdProfile jd = new JdProfile("Role", "senior", null, 5.0,
                List.of(new JdSkill("Java", "language", "required"), new JdSkill("REST APIs", "methodology", "required")),
                List.of(), List.of(), List.of());
        CandidateFacts chef = scoring.facts("doc_c", "Chef", cvWith(7, "Chocolate tempering"),
                "Let the dough rest overnight before shaping.", jd);

        assertThat(chef.matchedRequired()).isEmpty();
        assertThat(chef.exp()).isZero();
    }

    @Test
    void softSkillRequirementDoesNotPutCvInTheField() {
        // BACKEND_JD lists Communication as preferred; the chef shows it, which still counts toward coverage
        CandidateFacts chef = scoring.facts("doc_c", "Chef", cvWith(7, "Menu costing"),
                "Clear communication with front-of-house staff.", BACKEND_JD);

        assertThat(chef.prefCov()).isEqualTo(1.0);
        assertThat(chef.exp()).isZero();
    }

    @Test
    void adjacentFieldKeepsExperience() {
        // Python is not asked for, but it is in the same Backend Development domain as Java
        CandidateFacts junior = scoring.facts("doc_j", "Junior", cvWith(1, "Python"), "Junior developer.", BACKEND_JD);

        assertThat(junior.exp()).isCloseTo(0.2, within(1e-9));
    }

    @Test
    void softSkillsAloneAreNotTheField() {
        CandidateFacts chef = scoring.facts("doc_c", "Chef", cvWith(7, "Teamwork", "Menu costing"),
                "Pastry chef.", BACKEND_JD);

        assertThat(chef.exp()).isZero();
    }

    @Test
    void holdingAnyJdSkillKeepsExperience() {
        CandidateFacts c = scoring.facts("doc_x", "X", cvWith(5, "Menu costing"), "Hosted the site on AWS.", BACKEND_JD);

        assertThat(c.exp()).isEqualTo(1.0);
    }

    @Test
    void jdWithoutSkillsKeepsExperience() {
        JdProfile jd = new JdProfile("Role", "mid", null, 5.0, List.of(), List.of(), List.of(), List.of());

        assertThat(scoring.facts("doc_x", "X", cvWith(4, "Menu costing"), "", jd).exp()).isCloseTo(0.8, within(1e-9));
    }

    private static ScoredCandidate scored(String id, int finalScore, double reqCov, Double years) {
        CandidateFacts facts = new CandidateFacts(id, id, reqCov, 0, 1, 1, 50.0, years, List.of(), List.of(), 3);
        return new ScoredCandidate(facts, null, finalScore, List.of(), List.of(), "");
    }

    @Test
    void rankingTieBreaks() {
        List<ScoredCandidate> list = new ArrayList<>(List.of(
                scored("doc_b", 50, 0.5, 5.0), scored("doc_a", 50, 0.5, 5.0), scored("doc_c", 50, 0.5, 9.0),
                scored("doc_d", 50, 0.9, 1.0), scored("doc_e", 50, 0.5, null), scored("doc_z", 60, 0.1, null)));

        list.sort(ScoringService.RANKING);

        assertThat(list).extracting(s -> s.facts().candidateId())
                .containsExactly("doc_z", "doc_d", "doc_c", "doc_a", "doc_b", "doc_e");
    }
}
