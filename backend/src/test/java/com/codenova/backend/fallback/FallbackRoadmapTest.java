package com.codenova.backend.fallback;

import com.codenova.backend.dto.applicant.HaveItem;
import com.codenova.backend.dto.applicant.MissingItem;
import com.codenova.backend.dto.applicant.Phase;
import com.codenova.backend.dto.applicant.Slot;
import com.codenova.backend.llm.output.RoadmapOut;
import com.codenova.backend.service.RoadmapSlots;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class FallbackRoadmapTest {

    private final FallbackRoadmap fallback = new FallbackRoadmap();
    private final RoadmapSlots slots = new RoadmapSlots();
    private final List<MissingItem> gaps = List.of(
            new MissingItem("AWS", "skill", "required", "high", "x"),
            new MissingItem("Kafka", "skill", "preferred", "medium", "y"));
    private final List<HaveItem> have = List.of(
            new HaveItem("Python", "skill", "x", "strong"), new HaveItem("SQL", "skill", "y", "strong"));

    @Test
    void capstoneIsLast() {
        RoadmapOut out = fallback.build(slots.slots(12), gaps, have, "Backend Engineer");

        assertThat(out.phases()).hasSize(6);
        assertThat(out.phases().get(5).title()).isEqualTo("Capstone project and CV update");
        assertThat(out.phases().get(5).focusSkills()).containsExactly("AWS", "Kafka");
    }

    @Test
    void everyGapCovered() {
        RoadmapOut out = fallback.build(slots.slots(12), gaps, have, "Backend Engineer");

        for (MissingItem gap : gaps) {
            assertThat(out.phases()).anySatisfy(p -> assertThat(p.focusSkills()).contains(gap.requirement()));
        }
        assertThat(out.phases().get(0).title()).isEqualTo("Weeks 1–2: AWS");
        assertThat(out.phases().get(0).resources()).extracting("name").containsExactly("Official AWS documentation");
        assertThat(out.phases().get(0).milestone()).isEqualTo("A working mini-project that uses AWS");
        assertThat(out.phases().get(0).activities()).contains("Build a small project using AWS");
        assertThat(out.finalOutcome()).isEqualTo("Ready to apply for Backend Engineer with evidence for AWS, Kafka");
    }

    @Test
    void noGapsStillFillsEverySlot() {
        RoadmapOut out = fallback.build(slots.slots(4), List.of(), have, "Backend Engineer");

        assertThat(out.phases()).hasSize(4);
        assertThat(out.phases()).allSatisfy(p -> assertThat(p.focusSkills()).isNotEmpty());
        assertThat(out.phases().get(0).title()).isEqualTo("Week 1: Python");
        assertThat(out.phases().get(1).focusSkills()).containsExactly("SQL");
    }

    @Test
    void noGapsAndNoSkillsUsesRole() {
        RoadmapOut out = fallback.build(slots.slots(2), List.of(), List.of(), "Data Analyst");

        assertThat(out.phases().get(0).focusSkills()).containsExactly("Core skills for Data Analyst");
    }

    @Test
    void singleSlotTakesTopThreeGaps() {
        List<MissingItem> four = List.of(
                new MissingItem("AWS", "skill", "required", "high", ""), new MissingItem("Kafka", "skill", "required", "high", ""),
                new MissingItem("Go", "skill", "required", "high", ""), new MissingItem("Rust", "skill", "preferred", "low", ""));

        RoadmapOut out = fallback.build(slots.slots(1), four, have, "Backend Engineer");

        assertThat(out.phases()).hasSize(1);
        assertThat(out.phases().get(0).focusSkills()).containsExactly("AWS", "Kafka", "Go");
        assertThat(out.phases().get(0).startWeek()).isEqualTo(1);
    }

    @Test
    void experienceGapsAreNotStudyTopics() {
        List<MissingItem> mixed = List.of(new MissingItem("5 years of experience", "experience", "required", "high", ""),
                new MissingItem("AWS", "skill", "required", "high", ""));

        RoadmapOut out = fallback.build(slots.slots(4), mixed, have, "Backend Engineer");

        assertThat(out.phases()).flatExtracting(Phase::focusSkills).doesNotContain("5 years of experience");
    }

    @Test
    void phasesUseSlotWeeks() {
        List<Slot> s = slots.slots(7);
        RoadmapOut out = fallback.build(s, gaps, have, "Backend Engineer");

        for (int i = 0; i < s.size(); i++) {
            assertThat(out.phases().get(i).slot()).isEqualTo(s.get(i).slot());
            assertThat(out.phases().get(i).startWeek()).isEqualTo(s.get(i).startWeek());
            assertThat(out.phases().get(i).endWeek()).isEqualTo(s.get(i).endWeek());
        }
    }
}
