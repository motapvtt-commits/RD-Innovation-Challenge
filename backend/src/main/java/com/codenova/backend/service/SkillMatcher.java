package com.codenova.backend.service;

import com.codenova.backend.dto.profile.CvProfile;
import com.codenova.backend.dto.profile.CvSkill;
import com.codenova.backend.fallback.SkillDictionary;
import org.springframework.stereotype.Component;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Decides whether a CV shows a skill: first by its extracted skills (alias-aware), then by a
 * whole-token search of the CV text. Two-letter plain words such as "Go" or "R" are never
 * searched in text (too many false hits), but symbol names such as "C#" are. Names that are also
 * everyday words, such as "REST" or "Excel", match in text only in their own capitalization.
 */
@Component
public class SkillMatcher {

    /**
     * Technology names that are also everyday English words ("let the dough rest", "I excel at"). In free text they
     * count only in this exact casing; a CV's extracted skills still match in any case.
     */
    private static final Map<String, String> PROPER_CASE = Map.ofEntries(
            Map.entry("rest", "REST"), Map.entry("excel", "Excel"), Map.entry("node", "Node"),
            Map.entry("react", "React"), Map.entry("spring", "Spring"), Map.entry("oracle", "Oracle"),
            Map.entry("express", "Express"), Map.entry("swift", "Swift"), Map.entry("rust", "Rust"),
            Map.entry("flask", "Flask"), Map.entry("ruby", "Ruby"), Map.entry("rails", "Rails"),
            Map.entry("dart", "Dart"), Map.entry("spark", "Spark"), Map.entry("helm", "Helm"),
            Map.entry("jest", "Jest"), Map.entry("maven", "Maven"), Map.entry("airflow", "Airflow"),
            Map.entry("snowflake", "Snowflake"), Map.entry("elixir", "Elixir"), Map.entry("postman", "Postman"),
            Map.entry("selenium", "Selenium"), Map.entry("bash", "Bash"), Map.entry("bootstrap", "Bootstrap"),
            Map.entry("storybook", "Storybook"), Map.entry("flutter", "Flutter"), Map.entry("pandas", "Pandas"),
            Map.entry("ionic", "Ionic"));

    private final SkillDictionary dictionary;
    private final Map<String, Pattern> patterns = new ConcurrentHashMap<>();

    public SkillMatcher(SkillDictionary dictionary) {
        this.dictionary = dictionary;
    }

    public boolean has(CvProfile cv, String cvText, String skill) {
        if (skill == null || skill.isBlank()) {
            return false;
        }
        return findSkill(cv, skill).isPresent() || firstMention(cvText, skill) >= 0;
    }

    /**
     * True when one of the CV's extracted skills is in the same technical domain as one of the given skills. Soft
     * skills and unknown skills ("Other") never count: they say nothing about the field.
     */
    public boolean sharesDomain(CvProfile cv, List<String> skills) {
        if (cv == null || skills == null) {
            return false;
        }
        Set<String> fields = skills.stream().map(dictionary::domainOf)
                .filter(d -> !SkillDictionary.OTHER_DOMAIN.equals(d) && !SkillDictionary.SOFT_DOMAIN.equals(d))
                .collect(Collectors.toSet());
        return cv.skills().stream().map(s -> dictionary.domainOf(s.name())).anyMatch(fields::contains);
    }

    /** True for skills in the dictionary's Soft Skills domain, such as Communication, Teamwork or Agile. */
    public boolean isSoftSkill(String skill) {
        return SkillDictionary.SOFT_DOMAIN.equals(dictionary.domainOf(skill));
    }

    /** The CV's extracted skill with the same normalized name, if any. */
    public Optional<CvSkill> findSkill(CvProfile cv, String skill) {
        if (cv == null || skill == null || skill.isBlank()) {
            return Optional.empty();
        }
        String key = dictionary.normalize(skill);
        return cv.skills().stream().filter(owned -> key.equals(dictionary.normalize(owned.name()))).findFirst();
    }

    /** Start index of the earliest whole-token mention of the skill or any of its spellings, or -1. */
    public int firstMention(String text, String skill) {
        if (text == null || text.isBlank() || skill == null || skill.isBlank()) {
            return -1;
        }
        int first = -1;
        for (String term : searchTerms(skill)) {
            Matcher m = patterns.computeIfAbsent(term, SkillMatcher::compile).matcher(text);
            if (m.find() && (first < 0 || m.start() < first)) {
                first = m.start();
            }
        }
        return first;
    }

    private Set<String> searchTerms(String skill) {
        Set<String> terms = new LinkedHashSet<>();
        terms.add(SkillDictionary.clean(skill));
        dictionary.find(skill).ifPresent(entry -> {
            terms.add(SkillDictionary.clean(entry.name()));
            entry.aliases().forEach(alias -> terms.add(SkillDictionary.clean(alias)));
        });
        terms.removeIf(term -> !searchable(term));
        return terms;
    }

    private static boolean searchable(String term) {
        if (term.length() >= 3) {
            return true;
        }
        return term.chars().anyMatch(c -> !Character.isLetterOrDigit(c) && c != ' ');
    }

    private static Pattern compile(String term) {
        String exact = PROPER_CASE.get(term);
        String body = Pattern.quote(exact != null ? exact : term).replace(" ", "\\E\\s+\\Q");
        int flags = exact != null ? 0 : Pattern.CASE_INSENSITIVE;
        return Pattern.compile("(?<![A-Za-z0-9])" + body + "(?![A-Za-z0-9+#])", flags);
    }
}
