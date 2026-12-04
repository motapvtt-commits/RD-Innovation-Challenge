package com.codenova.backend.dto.profile;

import com.codenova.backend.llm.Coerce;

import java.util.List;

public record Experience(String title, String company, String start, String end, List<String> highlights) {

    public Experience {
        highlights = Coerce.list(highlights);
    }
}
