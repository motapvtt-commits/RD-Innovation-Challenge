package com.codenova.backend.dto.recruiter;

import java.util.Map;

/** One JD skill across all candidates; {@code has} is keyed by candidate id in ranking order. */
public record MatrixRow(String requirement, String importance, boolean teamGap, Map<String, Boolean> has) {
}
