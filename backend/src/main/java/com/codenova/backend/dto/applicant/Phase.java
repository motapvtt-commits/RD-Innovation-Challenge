package com.codenova.backend.dto.applicant;

import com.codenova.backend.llm.Coerce;

import java.util.List;

/** One roadmap phase covering one slot of weeks. */
public record Phase(int slot, int startWeek, int endWeek, String title, List<String> focusSkills,
                    List<String> objectives, List<String> activities, List<Resource> resources, String milestone) {

    public Phase {
        title = title == null ? "" : title;
        focusSkills = Coerce.list(focusSkills);
        objectives = Coerce.list(objectives);
        activities = Coerce.list(activities);
        resources = Coerce.list(resources);
        milestone = milestone == null ? "" : milestone;
    }
}
