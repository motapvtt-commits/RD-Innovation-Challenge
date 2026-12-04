package com.codenova.backend.dto;

import tools.jackson.databind.JsonNode;

import java.util.List;

/** Response of {@code GET /api/documents/{id}}; {@code profile} is null until the document is extracted. */
public record DocumentDetailResponse(String id, String kind, String filename, int charCount, String preview,
                                     List<String> warnings, JsonNode profile) {
}
