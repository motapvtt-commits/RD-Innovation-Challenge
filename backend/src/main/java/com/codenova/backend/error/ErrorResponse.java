package com.codenova.backend.error;

import java.util.Map;

/** The error body: {@code {"error": {"code", "message", "details"}}}. */
public record ErrorResponse(Body error) {

    public record Body(String code, String message, Map<String, Object> details) {
    }

    public static ErrorResponse of(ErrorCode code, String message, Map<String, Object> details) {
        return new ErrorResponse(new Body(code.name(), message, details == null ? Map.of() : details));
    }
}
