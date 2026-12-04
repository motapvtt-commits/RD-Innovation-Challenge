package com.codenova.backend.service;

import com.codenova.backend.dto.profile.CvProfile;
import com.codenova.backend.dto.profile.CvSkill;
import com.codenova.backend.fallback.SkillDictionary;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class SkillMatcherTest {

    private final SkillMatcher matcher = new SkillMatcher(new SkillDictionary());
    private final CvProfile emptyCv = new CvProfile(null, null, null, List.of(), List.of(), List.of(), List.of(), "");

    private static CvProfile cvWith(String... skills) {
        List<CvSkill> list = java.util.Arrays.stream(skills).map(s -> new CvSkill(s, "other", null, "")).toList();
        return new CvProfile(null, null, null, list, List.of(), List.of(), List.of(), "");
    }

    @Test
    void matchesProfileSkillViaAlias() {
        assertThat(matcher.has(cvWith("React.js"), "", "react")).isTrue();
    }

    @Test
    void matchesWholeWordInText() {
        assertThat(matcher.has(emptyCv, "Built APIs with Java and Spring", "Java")).isTrue();
    }

    @Test
    void doesNotMatchInsideWord() {
        assertThat(matcher.has(emptyCv, "Expert in JavaScript", "Java")).isFalse();
    }

    @Test
    void everydayWordsInTextAreNotSkills() {
        String chef = "Let the dough rest overnight. I excel at plating. Each node of the supply chain was checked. "
                + "Staff react quickly at the helm of a busy kitchen; good airflow keeps the maven of pastry calm.";

        assertThat(matcher.has(emptyCv, chef, "REST APIs")).isFalse();
        assertThat(matcher.has(emptyCv, chef, "Excel")).isFalse();
        assertThat(matcher.has(emptyCv, chef, "Node.js")).isFalse();
        assertThat(matcher.has(emptyCv, chef, "React")).isFalse();
        assertThat(matcher.has(emptyCv, chef, "Helm")).isFalse();
        assertThat(matcher.has(emptyCv, chef, "Airflow")).isFalse();
        assertThat(matcher.has(emptyCv, chef, "Maven")).isFalse();
    }

    @Test
    void everydayWordsMonitoringIsNotObservability() {
        assertThat(matcher.has(emptyCv, "Monitoring fridge temperatures daily.", "Observability")).isFalse();
    }

    @Test
    void technologyNamesInTheirOwnCaseStillMatch() {
        String dev = "Built REST services in Node with React and reported in Excel; deployed with Helm and Maven.";

        assertThat(matcher.has(emptyCv, dev, "REST APIs")).isTrue();
        assertThat(matcher.has(emptyCv, dev, "Node.js")).isTrue();
        assertThat(matcher.has(emptyCv, dev, "React")).isTrue();
        assertThat(matcher.has(emptyCv, dev, "Excel")).isTrue();
        assertThat(matcher.has(emptyCv, dev, "Helm")).isTrue();
        assertThat(matcher.has(emptyCv, dev, "Maven")).isTrue();
        assertThat(matcher.has(emptyCv, "Designed RESTful APIs and a rest api gateway", "REST APIs")).isTrue();
    }

    @Test
    void shortSkillsNeedProfile() {
        assertThat(matcher.has(emptyCv, "Let's go to the shop", "Go")).isFalse();
        assertThat(matcher.has(cvWith("Golang"), "", "Go")).isTrue();
    }

    @Test
    void symbolsInNames() {
        assertThat(matcher.has(emptyCv, "C++ and Python", "C++")).isTrue();
        assertThat(matcher.has(emptyCv, "Built services in C# and SQL", "C#")).isTrue();
        assertThat(matcher.has(emptyCv, "Built services in C and SQL", "C#")).isFalse();
    }

    @Test
    void aliasInTextCounts() {
        assertThat(matcher.has(emptyCv, "Deployed on k8s clusters", "Kubernetes")).isTrue();
    }

    @Test
    void nullOrBlankInputsAreFalse() {
        assertThat(matcher.has(null, null, "Java")).isFalse();
        assertThat(matcher.has(emptyCv, "Java", " ")).isFalse();
    }

    @Test
    void firstMentionGivesEarliestPosition() {
        assertThat(matcher.firstMention("We use Python and k8s and Kubernetes", "Kubernetes")).isEqualTo(18);
        assertThat(matcher.firstMention("Nothing here", "Kubernetes")).isEqualTo(-1);
    }
}
