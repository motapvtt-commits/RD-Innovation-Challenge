package com.codenova.backend.dto.profile;

import com.codenova.backend.llm.Coerce;
import jakarta.validation.Valid;

import java.util.List;

/** Structured CV data. Contact details are never extracted. Lists are never null. */
public record CvProfile(String name, String headline, Double totalYearsExperience,
                        List<@Valid CvSkill> skills, List<Experience> experience, List<Education> education,
                        List<String> certifications, String summary) {

    public CvProfile {
        totalYearsExperience = Coerce.clamp(totalYearsExperience, 0, 50);
        skills = Coerce.list(skills);
        experience = Coerce.list(experience);
        education = Coerce.list(education);
        certifications = Coerce.list(certifications);
        summary = summary == null ? "" : summary;
    }

    public CvProfile withSkills(List<CvSkill> newSkills) {
        return new CvProfile(name, headline, totalYearsExperience, newSkills, experience, education, certifications, summary);
    }
}
