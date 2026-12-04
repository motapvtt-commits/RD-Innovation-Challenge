package com.codenova.backend.fallback;

import com.codenova.backend.dto.profile.CvProfile;
import com.codenova.backend.dto.profile.CvSkill;
import com.codenova.backend.dto.profile.JdProfile;
import com.codenova.backend.dto.profile.JdSkill;
import com.codenova.backend.service.SkillMatcher;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

class FallbackExtractorTest {

    private final SkillDictionary dictionary = new SkillDictionary();
    private final FallbackExtractor extractor = new FallbackExtractor(dictionary, new SkillMatcher(dictionary));

    @Test
    void cvKeywords() {
        CvProfile cv = extractor.cv("""
                Jane Doe
                Backend developer with 5+ years of experience building web services.
                Worked with Python, Django and AWS for 3 years at Acme.
                """);

        assertThat(cv.skills()).extracting(CvSkill::name).contains("Python", "Django", "AWS");
        assertThat(cv.skills()).allSatisfy(s -> {
            assertThat(s.years()).isNull();
            assertThat(s.evidence()).isEqualTo("Mentioned in the CV");
        });
        assertThat(cv.skills()).filteredOn(s -> s.name().equals("Python")).first()
                .extracting(CvSkill::category).isEqualTo("language");
        assertThat(cv.totalYearsExperience()).isEqualTo(5.0);
        assertThat(cv.name()).isNull();
        assertThat(cv.headline()).isNull();
        assertThat(cv.experience()).isEmpty();
        assertThat(cv.summary()).isEqualTo("Skills found by keyword matching because the AI was unavailable.");
    }

    @Test
    void cvWithoutYearsHasNullExperience() {
        assertThat(extractor.cv("Graduate who enjoys Java").totalYearsExperience()).isNull();
    }

    @Test
    void yearsAreCappedAt50() {
        assertThat(extractor.cv("Java developer, 75 years of experience").totalYearsExperience()).isEqualTo(50.0);
    }

    @Test
    void jdImportance() {
        JdProfile jd = extractor.jd("""
                Senior Backend Engineer
                Requirements: Java, Spring Boot
                Nice to have: Kubernetes
                5 years experience with distributed systems.
                """);

        Map<String, String> importance = jd.skills().stream()
                .collect(Collectors.toMap(JdSkill::name, JdSkill::importance, (a, b) -> a));
        assertThat(importance).containsEntry("Java", "required")
                .containsEntry("Spring Boot", "required")
                .containsEntry("Kubernetes", "preferred");
        assertThat(jd.minYearsExperience()).isEqualTo(5.0);
        assertThat(jd.title()).isEqualTo("Senior Backend Engineer");
        assertThat(jd.seniority()).isEqualTo("senior");
        assertThat(jd.domain()).isNull();
        assertThat(jd.responsibilities()).isEmpty();
    }

    @Test
    void jdSeniorityFromTextWhenTitleHasNone() {
        JdProfile jd = extractor.jd("Backend Engineer\nWe want a junior developer who knows Java.");
        assertThat(jd.seniority()).isEqualTo("junior");
    }

    @Test
    void jdTitleIsCutTo80Characters() {
        JdProfile jd = extractor.jd("\n\n" + "A".repeat(120) + "\nJava");
        assertThat(jd.title()).hasSize(80);
        assertThat(jd.seniority()).isEqualTo("unknown");
    }

    @Test
    void skillsAreInOrderOfFirstMention() {
        CvProfile cv = extractor.cv("Docker first, then Python, then Java.");
        assertThat(cv.skills()).extracting(CvSkill::name).containsExactly("Docker", "Python", "Java");
    }
}
