package com.codenova.backend.dto.applicant;

import jakarta.validation.constraints.NotBlank;

/** Endpoint 7 body. {@code force} skips the LLM cache. */
public record AnalysisRequest(@NotBlank String cvDocumentId, @NotBlank String jdDocumentId, boolean force) {
}
