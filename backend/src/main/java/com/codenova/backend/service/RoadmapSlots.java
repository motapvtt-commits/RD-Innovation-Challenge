package com.codenova.backend.service;

import com.codenova.backend.dto.applicant.Slot;
import com.codenova.backend.error.ApiException;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Timeframe arithmetic: units to weeks, labels, and the fixed week slots a roadmap must fill. */
@Component
public class RoadmapSlots {

    static final int MAX_WEEKS = 52;

    public int weeks(int value, String unit) {
        int weeks = switch (normalize(unit)) {
            case "weeks" -> value;
            case "months" -> value * 4;
            default -> throw ApiException.validation("timeframeUnit must be weeks or months");
        };
        if (weeks < 1 || weeks > MAX_WEEKS) {
            throw ApiException.validation("Timeframe must be 1–52 weeks");
        }
        return weeks;
    }

    public String label(int value, String unit) {
        String plural = normalize(unit);
        return value + " " + (value == 1 ? plural.substring(0, plural.length() - 1) : plural);
    }

    /** One-week slots up to 6 weeks, two-week slots up to 16, four-week slots beyond; the last slot may be shorter. */
    public List<Slot> slots(int weeks) {
        int length = weeks <= 6 ? 1 : weeks <= 16 ? 2 : 4;
        List<Slot> slots = new ArrayList<>();
        for (int start = 1, n = 1; start <= weeks; start += length, n++) {
            slots.add(new Slot(n, start, Math.min(weeks, start + length - 1)));
        }
        return slots;
    }

    private static String normalize(String unit) {
        return unit == null ? "" : unit.strip().toLowerCase(Locale.ROOT);
    }
}
