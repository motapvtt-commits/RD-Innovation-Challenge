package com.codenova.backend.entity;

/** A CV or a job description, with the text-length limits from the spec. */
public enum DocumentKind {
    CV(200, 12_000),
    JD(100, 8_000);

    private final int minChars;
    private final int maxChars;

    DocumentKind(int minChars, int maxChars) {
        this.minChars = minChars;
        this.maxChars = maxChars;
    }

    public int minChars() {
        return minChars;
    }

    public int maxChars() {
        return maxChars;
    }
}
