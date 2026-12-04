package com.codenova.backend.llm;

import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;

/** Lenient clean-up of model output: bad enum values and odd numbers are repaired, not fatal. */
public final class Coerce {

    private Coerce() {
    }

    /** {@code value} trimmed and lower-cased if it is one of {@code allowed}, else {@code fallback}. */
    public static String oneOf(String value, Set<String> allowed, String fallback) {
        if (value == null) {
            return fallback;
        }
        String normalised = value.trim().toLowerCase(Locale.ROOT);
        return allowed.contains(normalised) ? normalised : fallback;
    }

    /** Never null; null elements dropped. */
    public static <T> List<T> list(List<T> list) {
        if (list == null) {
            return List.of();
        }
        return list.stream().filter(Objects::nonNull).toList();
    }

    /** Null and NaN stay null; anything else is bounded to [min, max]. */
    public static Double clamp(Double value, double min, double max) {
        if (value == null || value.isNaN()) {
            return null;
        }
        return Math.max(min, Math.min(max, value));
    }
}
