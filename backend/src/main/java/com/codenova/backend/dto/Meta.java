package com.codenova.backend.dto;

import java.util.ArrayList;
import java.util.List;

/** How an AI-backed result was produced. {@code source} is llm, cache or fallback. */
public record Meta(String source, int attempts, long durationMs, List<String> warnings) {

    public Meta {
        warnings = warnings == null ? List.of() : List.copyOf(warnings);
    }

    public static Meta cache() {
        return new Meta("cache", 0, 0, List.of());
    }

    public static Meta llm(int attempts, long durationMs) {
        return new Meta("llm", attempts, durationMs, List.of());
    }

    public static Meta fallback(int attempts, long durationMs, List<String> warnings) {
        return new Meta("fallback", attempts, durationMs, warnings);
    }

    public Meta withWarnings(List<String> extra) {
        if (extra == null || extra.isEmpty()) {
            return this;
        }
        List<String> all = new ArrayList<>(warnings);
        all.addAll(extra);
        return new Meta(source, attempts, durationMs, all);
    }
}
