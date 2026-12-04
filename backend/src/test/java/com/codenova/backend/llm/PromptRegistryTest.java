package com.codenova.backend.llm;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class PromptRegistryTest {

    private final PromptRegistry registry = new PromptRegistry();

    @Test
    void everyTaskLoads() {
        for (Task task : Task.values()) {
            PromptSpec spec = registry.get(task);
            assertThat(spec.system()).as(task.name()).contains("OUTPUT RULES").doesNotContain("{RULES}");
            assertThat(spec.schema().get("type").asString()).as(task.name()).isEqualTo("object");
            assertThat(spec.schema().get("properties")).as(task.name()).isNotNull();
        }
    }

    @Test
    void keysAreCamelCase() {
        assertThat(registry.get(Task.CV_EXTRACT).system())
                .contains("totalYearsExperience").doesNotContain("total_years_experience");
        assertThat(registry.get(Task.CANDIDATE_EVALUATION).system())
                .contains("recommendedCandidateId").doesNotContain("recommended_candidate_id");
    }

    @Test
    void roadmapTemperature() {
        assertThat(Task.ROADMAP.temperature()).isEqualTo(0.4);
        assertThat(Task.CV_EXTRACT.cacheTag()).isEqualTo("cv_extract@v1");
    }
}
