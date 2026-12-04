package com.codenova.backend.llm;

/** One LLM task: its prompt files, sampling temperature and cache version. */
public enum Task {
    CV_EXTRACT("cv_extract", 0.1),
    JD_EXTRACT("jd_extract", 0.1),
    GAP_ANALYSIS("gap_analysis", 0.1),
    ROADMAP("roadmap", 0.4),
    CANDIDATE_EVALUATION("candidate_evaluation", 0.1),
    SKILL_RELATIONS("skill_relations", 0.1);

    private final String fileName;
    private final double temperature;

    Task(String fileName, double temperature) {
        this.fileName = fileName;
        this.temperature = temperature;
    }

    public String fileName() {
        return fileName;
    }

    public double temperature() {
        return temperature;
    }

    /** Bump when a prompt or schema changes, so stale cache entries stop matching. */
    public String version() {
        return "v1";
    }

    public String cacheTag() {
        return fileName + "@" + version();
    }
}
