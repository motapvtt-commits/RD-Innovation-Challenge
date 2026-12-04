package com.codenova.backend.fallback;

import com.codenova.backend.dto.profile.CvProfile;
import com.codenova.backend.dto.profile.CvSkill;
import com.codenova.backend.dto.profile.JdProfile;
import com.codenova.backend.dto.profile.JdSkill;
import com.codenova.backend.service.SkillMatcher;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Rule-based CV and JD extraction by dictionary keyword search, used when the LLM is unavailable. */
@Component
public class FallbackExtractor {

    static final String CV_SUMMARY = "Skills found by keyword matching because the AI was unavailable.";
    static final String CV_EVIDENCE = "Mentioned in the CV";

    private static final Pattern YEARS = Pattern.compile("(?i)(\\d{1,2})\\+?\\s*(?:years|yrs)");
    private static final Pattern PREFERRED = Pattern.compile("(?i)\\b(?:preferred|nice to have|bonus|plus|advantage)");
    private static final List<String> SENIORITY_ORDER = List.of("intern", "junior", "mid", "senior", "lead");
    private static final int MAX_TITLE = 80;

    private final SkillDictionary dictionary;
    private final SkillMatcher matcher;

    public FallbackExtractor(SkillDictionary dictionary, SkillMatcher matcher) {
        this.dictionary = dictionary;
        this.matcher = matcher;
    }

    public CvProfile cv(String text) {
        List<CvSkill> skills = mentions(text).stream()
                .map(m -> new CvSkill(m.entry().name(), m.entry().category(), null, CV_EVIDENCE))
                .toList();
        return new CvProfile(null, null, years(text), skills, List.of(), List.of(), List.of(), CV_SUMMARY);
    }

    public JdProfile jd(String text) {
        List<JdSkill> skills = mentions(text).stream()
                .map(m -> new JdSkill(m.entry().name(), m.entry().category(),
                        PREFERRED.matcher(lineAt(text, m.index())).find() ? "preferred" : "required"))
                .toList();
        String title = title(text);
        return new JdProfile(title, seniority(title, text), null, years(text), skills, List.of(), List.of(), List.of());
    }

    private record Mention(SkillEntry entry, int index) {
    }

    private List<Mention> mentions(String text) {
        List<Mention> found = new ArrayList<>();
        for (SkillEntry entry : dictionary.entries()) {
            int index = matcher.firstMention(text, entry.name());
            if (index >= 0) {
                found.add(new Mention(entry, index));
            }
        }
        found.sort(Comparator.comparingInt(Mention::index));
        return found;
    }

    private static Double years(String text) {
        if (text == null) {
            return null;
        }
        Matcher m = YEARS.matcher(text);
        int best = -1;
        while (m.find()) {
            best = Math.max(best, Integer.parseInt(m.group(1)));
        }
        return best < 0 ? null : (double) Math.min(best, 50);
    }

    private static String lineAt(String text, int index) {
        int start = text.lastIndexOf('\n', index) + 1;
        int end = text.indexOf('\n', index);
        return text.substring(start, end < 0 ? text.length() : end);
    }

    private static String title(String text) {
        if (text == null) {
            return null;
        }
        return text.lines().map(String::strip).filter(line -> !line.isEmpty()).findFirst()
                .map(line -> line.length() > MAX_TITLE ? line.substring(0, MAX_TITLE) : line)
                .orElse(null);
    }

    private static String seniority(String title, String text) {
        for (String source : new String[] {title, text}) {
            if (source == null) {
                continue;
            }
            String lower = source.toLowerCase(Locale.ROOT);
            for (String level : SENIORITY_ORDER) {
                if (Pattern.compile("\\b" + level + "\\b").matcher(lower).find()) {
                    return level;
                }
            }
        }
        return "unknown";
    }
}
