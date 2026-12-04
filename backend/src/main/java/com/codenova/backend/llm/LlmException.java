package com.codenova.backend.llm;

import java.util.Locale;

/**
 * The LLM could not produce a usable result. Callers catch it and fall back to rule-based results;
 * it never becomes an HTTP error.
 */
public class LlmException extends RuntimeException {

    public enum Kind { UNAVAILABLE, INVALID_OUTPUT, MISCONFIGURED }

    private final Kind kind;
    private final int attempts;

    public LlmException(Kind kind, String message, int attempts) {
        super(message);
        this.kind = kind;
        this.attempts = attempts;
    }

    public Kind kind() {
        return kind;
    }

    public int attempts() {
        return attempts;
    }

    /** Only transport problems (timeouts, refused connections, 429, 5xx) are worth retrying. */
    public boolean retryable() {
        return kind == Kind.UNAVAILABLE;
    }

    public LlmException withAttempts(int attempts) {
        return new LlmException(kind, getMessage(), attempts);
    }

    public String fallbackWarning() {
        String reason = kind.name().toLowerCase(Locale.ROOT).replace('_', ' ');
        return "AI analysis unavailable (" + reason + "); showing rule-based results.";
    }
}
