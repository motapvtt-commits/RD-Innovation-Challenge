package com.codenova.backend.llm.output;

import com.codenova.backend.llm.Coerce;

import java.util.List;

/** What the skill-relations prompt returns. */
public record RelationsOut(List<DomainGroup> domains, List<Relation> relations) {

    public RelationsOut {
        domains = Coerce.list(domains);
        relations = Coerce.list(relations);
    }
}
