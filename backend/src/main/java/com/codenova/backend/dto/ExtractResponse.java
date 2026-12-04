package com.codenova.backend.dto;

/** Endpoint 5: the extracted CV or JD profile and how it was produced. */
public record ExtractResponse(String documentId, String kind, Object profile, Meta meta) {
}
