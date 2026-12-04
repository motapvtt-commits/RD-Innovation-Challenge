package com.codenova.backend.dto.recruiter;

/** Counts shown beside the graph: skill nodes, required JD skills, gaps, domains and skill-to-skill links. */
public record GraphStats(int skills, int required, int gaps, int domains, int relations) {
}
