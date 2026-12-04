package com.codenova.backend.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** One candidate's scores within an evaluation. {@code rank} is reserved in MySQL 8, hence rank_position. */
@Entity
@Table(name = "evaluation_candidates")
public class EvaluationCandidate {

    @Id
    @Column(length = 32)
    private String id;

    @Column(nullable = false, length = 32)
    private String evaluationId;

    @Column(nullable = false, length = 32)
    private String cvDocumentId;

    private String displayName;

    private double deterministicScore;

    private Double llmScore;

    private double finalScore;

    private int rankPosition;

    @Column(columnDefinition = "JSON")
    private String breakdownJson;

    protected EvaluationCandidate() {
    }

    public EvaluationCandidate(String id, String evaluationId, String cvDocumentId, String displayName,
                               double deterministicScore, Double llmScore, double finalScore, int rankPosition,
                               String breakdownJson) {
        this.id = id;
        this.evaluationId = evaluationId;
        this.cvDocumentId = cvDocumentId;
        this.displayName = displayName;
        this.deterministicScore = deterministicScore;
        this.llmScore = llmScore;
        this.finalScore = finalScore;
        this.rankPosition = rankPosition;
        this.breakdownJson = breakdownJson;
    }

    public String getId() { return id; }
    public String getEvaluationId() { return evaluationId; }
    public String getCvDocumentId() { return cvDocumentId; }
    public String getDisplayName() { return displayName; }
    public double getDeterministicScore() { return deterministicScore; }
    public Double getLlmScore() { return llmScore; }
    public double getFinalScore() { return finalScore; }
    public int getRankPosition() { return rankPosition; }
    public String getBreakdownJson() { return breakdownJson; }
}
