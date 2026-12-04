package com.codenova.backend.fallback;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class SkillDictionaryTest {

    private final SkillDictionary dictionary = new SkillDictionary();

    @Test
    void normalizesAliases() {
        assertThat(dictionary.normalize("ReactJS")).isEqualTo("react");
        assertThat(dictionary.normalize(" Node.js ")).isEqualTo("node");
        assertThat(dictionary.normalize("K8s")).isEqualTo("kubernetes");
        assertThat(dictionary.normalize("postgres")).isEqualTo("postgresql");
        assertThat(dictionary.normalize("JS")).isEqualTo("javascript");
        assertThat(dictionary.normalize("ts")).isEqualTo("typescript");
        assertThat(dictionary.normalize("GCP")).isEqualTo("google cloud");
        assertThat(dictionary.normalize("golang")).isEqualTo("go");
        assertThat(dictionary.normalize("Amazon   Web Services")).isEqualTo("aws");
        assertThat(dictionary.normalize("SpringBoot")).isEqualTo("spring boot");
        assertThat(dictionary.normalize("react.js")).isEqualTo("react");
        assertThat(dictionary.normalize("NodeJS")).isEqualTo("node");
    }

    @Test
    void unknownSkillsAreCleanedOnly() {
        assertThat(dictionary.normalize("  Underwater   Basket weaving ")).isEqualTo("underwater basket weaving");
        assertThat(dictionary.find("Underwater basket weaving")).isEmpty();
    }

    @Test
    void domains() {
        assertThat(dictionary.domainOf("AWS")).isEqualTo("Cloud & DevOps");
        assertThat(dictionary.domainOf("reactjs")).isEqualTo("Frontend Development");
        assertThat(dictionary.domainOf("Underwater basket weaving")).isEqualTo("Other");
    }

    @Test
    void findReturnsCanonicalEntry() {
        assertThat(dictionary.find("golang")).get().extracting(SkillEntry::name).isEqualTo("Go");
        assertThat(dictionary.find("k8s")).get().extracting(SkillEntry::category).isEqualTo("tool");
    }

    @Test
    void hasAtLeast150Skills() {
        assertThat(dictionary.entries()).hasSizeGreaterThanOrEqualTo(150);
    }

    @Test
    void usesOnlyKnownDomainsAndCategories() {
        assertThat(dictionary.entries()).allSatisfy(e -> {
            assertThat(e.domain()).isIn("Frontend Development", "Backend Development", "Data & Databases",
                    "Cloud & DevOps", "Mobile Development", "AI & Machine Learning", "Security",
                    "Testing & Quality", "Soft Skills");
            assertThat(e.category()).isIn("language", "framework", "tool", "cloud", "database", "methodology",
                    "soft_skill", "domain", "other");
        });
    }
}
