package com.codenova.backend.llm.output;

import com.codenova.backend.dto.applicant.HaveItem;
import com.codenova.backend.dto.applicant.MissingItem;
import com.codenova.backend.llm.Coerce;
import jakarta.validation.Valid;

import java.util.List;

/** What the gap-analysis prompt returns (and what the rule-based fallback produces). */
public record GapAnalysisOut(String summary, List<@Valid HaveItem> have, List<@Valid MissingItem> missing) {

    public GapAnalysisOut {
        summary = summary == null ? "" : summary.strip();
        have = Coerce.list(have);
        missing = Coerce.list(missing);
    }
}
