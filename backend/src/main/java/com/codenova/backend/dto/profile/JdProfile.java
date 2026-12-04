package com.codenova.backend.dto.profile;

import com.codenova.backend.llm.Coerce;
import jakarta.validation.Valid;

import java.util.List;
import java.util.Set;

/** Structured job requirements. Lists are never null. */
public record JdProfile(String title, String seniority, String domain, Double minYearsExperience,
                        List<@Valid JdSkill> skills, List<String> responsibilities,
                        List<String> educationRequirements, List<String> certifications) {

    public static final Set<String> SENIORITIES = Set.of("intern", "junior", "mid", "senior", "lead", "unknown");

    public JdProfile {
        seniority = Coerce.oneOf(seniority, SENIORITIES, "unknown");
        minYearsExperience = Coerce.clamp(minYearsExperience, 0, 50);
        skills = Coerce.list(skills);
        responsibilities = Coerce.list(responsibilities);
        educationRequirements = Coerce.list(educationRequirements);
        certifications = Coerce.list(certifications);
    }

    public JdProfile withSkills(List<JdSkill> newSkills) {
        return new JdProfile(title, seniority, domain, minYearsExperience, newSkills, responsibilities,
                educationRequirements, certifications);
    }
}
