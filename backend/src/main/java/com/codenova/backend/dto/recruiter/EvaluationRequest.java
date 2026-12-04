package com.codenova.backend.dto.recruiter;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

/** Endpoint 11 body: one JD and 2–10 unique CVs. */
public record EvaluationRequest(@NotBlank String jdDocumentId,
                                @NotNull @Size(min = 2, max = 10) List<@NotBlank String> cvDocumentIds) {
}
