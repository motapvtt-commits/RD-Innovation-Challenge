package com.codenova.backend.llm.output;

import com.codenova.backend.llm.Coerce;

import java.util.List;

/** A domain competency and the skills the model put in it. */
public record DomainGroup(String name, List<String> skills) {

    public DomainGroup {
        name = name == null ? "" : name.strip();
        skills = Coerce.list(skills);
    }
}
