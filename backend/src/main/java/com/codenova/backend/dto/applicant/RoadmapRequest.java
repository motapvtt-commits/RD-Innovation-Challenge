package com.codenova.backend.dto.applicant;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/** Endpoint 9 body. Unit is weeks or months (1 month = 4 weeks); hours default to 10. */
public record RoadmapRequest(@NotNull Integer timeframeValue, @NotBlank String timeframeUnit,
                             @Min(1) @Max(60) Integer hoursPerWeek) {

    public static final int DEFAULT_HOURS = 10;

    public RoadmapRequest {
        hoursPerWeek = hoursPerWeek == null ? DEFAULT_HOURS : hoursPerWeek;
    }
}
