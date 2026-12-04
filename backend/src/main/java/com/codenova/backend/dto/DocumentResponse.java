package com.codenova.backend.dto;

import java.util.List;

/** Response of {@code POST /api/documents}. */
public record DocumentResponse(String id, String kind, String filename, int charCount, String preview,
                               boolean deduplicated, List<String> warnings) {
}
