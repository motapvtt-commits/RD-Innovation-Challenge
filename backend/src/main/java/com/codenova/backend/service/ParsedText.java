package com.codenova.backend.service;

import java.util.List;

/** Clean document text plus any warnings (such as truncation) produced while reading it. */
public record ParsedText(String text, List<String> warnings) {

    public ParsedText {
        warnings = warnings == null ? List.of() : List.copyOf(warnings);
    }
}
