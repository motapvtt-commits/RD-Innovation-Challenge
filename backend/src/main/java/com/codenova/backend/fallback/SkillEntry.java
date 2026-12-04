package com.codenova.backend.fallback;

import java.util.List;

/** One known skill: display name, category, competency domain and alternative spellings. */
public record SkillEntry(String name, String category, String domain, List<String> aliases) {

    public SkillEntry {
        aliases = aliases == null ? List.of() : List.copyOf(aliases);
    }
}
