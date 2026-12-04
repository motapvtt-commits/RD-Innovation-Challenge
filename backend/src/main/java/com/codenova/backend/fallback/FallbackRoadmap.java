package com.codenova.backend.fallback;

import com.codenova.backend.dto.applicant.HaveItem;
import com.codenova.backend.dto.applicant.MissingItem;
import com.codenova.backend.dto.applicant.Phase;
import com.codenova.backend.dto.applicant.Resource;
import com.codenova.backend.dto.applicant.Slot;
import com.codenova.backend.llm.output.RoadmapOut;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Template roadmap used when the LLM is unavailable, and to fill phases the LLM left out.
 * Gaps (already in priority order) are spread over the slots; the last slot is a capstone.
 */
@Component
public class FallbackRoadmap {

    static final String CAPSTONE = "Capstone project and CV update";
    private static final Set<String> STUDY_TYPES = Set.of("skill", "certification");
    private static final int MAX_FOCUS = 3;

    public RoadmapOut build(List<Slot> slots, List<MissingItem> gaps, List<HaveItem> have, String role) {
        String target = role == null || role.isBlank() ? "the target role" : role;
        List<String> gapNames = gaps.stream().filter(g -> STUDY_TYPES.contains(g.type()))
                .map(MissingItem::requirement).distinct().toList();
        List<String> haveNames = have.stream().filter(h -> "skill".equals(h.type()))
                .map(HaveItem::requirement).distinct().toList();
        List<String> core = List.of("Core skills for " + target);
        List<String> top = !gapNames.isEmpty() ? first(gapNames) : !haveNames.isEmpty() ? first(haveNames) : core;

        List<Phase> phases = new ArrayList<>();
        int count = slots.size();
        if (count == 1) {
            phases.add(studyPhase(slots.get(0), top));
        } else {
            List<List<String>> buckets = new ArrayList<>();
            for (int i = 0; i < count - 1; i++) {
                buckets.add(new ArrayList<>());
            }
            for (int j = 0; j < gapNames.size(); j++) {
                List<String> bucket = buckets.get(j % (count - 1));
                if (bucket.size() < MAX_FOCUS) {
                    bucket.add(gapNames.get(j));
                }
            }
            int cycle = 0;
            for (int i = 0; i < count - 1; i++) {
                List<String> focus = buckets.get(i);
                if (focus.isEmpty()) {
                    focus = haveNames.isEmpty() ? core : List.of(haveNames.get(cycle++ % haveNames.size()));
                }
                phases.add(studyPhase(slots.get(i), focus));
            }
            phases.add(capstonePhase(slots.get(count - 1), top));
        }
        boolean nothingKnown = gapNames.isEmpty() && haveNames.isEmpty();
        String evidence = nothingKnown ? "its core skills" : String.join(", ", top);
        return new RoadmapOut(phases, "Ready to apply for " + target + " with evidence for " + evidence);
    }

    private static Phase studyPhase(Slot slot, List<String> focus) {
        List<String> objectives = new ArrayList<>();
        List<String> activities = new ArrayList<>();
        for (String x : focus) {
            objectives.add("Explain the core concepts of " + x);
            objectives.add("Complete one hands-on exercise with " + x);
            activities.add("Learn the fundamentals of " + x);
            activities.add("Build a small project using " + x);
            activities.add("Add " + x + " evidence to your CV or portfolio");
        }
        String skills = String.join(", ", focus);
        return new Phase(slot.slot(), slot.startWeek(), slot.endWeek(), weeks(slot) + ": " + skills, focus,
                objectives, activities, docs(focus), "A working mini-project that uses " + skills);
    }

    private static Phase capstonePhase(Slot slot, List<String> focus) {
        String skills = String.join(", ", focus);
        return new Phase(slot.slot(), slot.startWeek(), slot.endWeek(), CAPSTONE, focus,
                List.of("Combine " + skills + " in one portfolio project", "Show evidence for " + skills + " on your CV"),
                List.of("Build a capstone project that uses " + skills,
                        "Write a short README that explains your design choices",
                        "Update your CV and portfolio with the new evidence"),
                docs(focus), "A finished capstone project and an updated CV");
    }

    private static List<Resource> docs(List<String> focus) {
        return focus.stream().limit(MAX_FOCUS).map(x -> new Resource("Official " + x + " documentation", "documentation")).toList();
    }

    private static String weeks(Slot slot) {
        return slot.startWeek() == slot.endWeek()
                ? "Week " + slot.startWeek()
                : "Weeks " + slot.startWeek() + "–" + slot.endWeek();
    }

    private static List<String> first(List<String> names) {
        return List.copyOf(names.subList(0, Math.min(MAX_FOCUS, names.size())));
    }
}
