package com.codenova.backend.dto.applicant;

/** Years the job asks for against years the CV shows; either may be null when unknown. */
public record ExperienceGap(Double requiredYears, Double candidateYears) {
}
