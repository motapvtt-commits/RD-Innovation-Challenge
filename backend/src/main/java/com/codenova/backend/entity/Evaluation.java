package com.codenova.backend.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

/** One recruiter evaluation; resultJson holds the full API response, graphJson the skill graph once built. */
@Entity
@Table(name = "evaluations")
public class Evaluation {

    @Id
    @Column(length = 32)
    private String id;

    @Column(nullable = false, length = 32)
    private String jdDocumentId;

    @Column(columnDefinition = "JSON", nullable = false)
    private String resultJson;

    @Column(columnDefinition = "JSON")
    private String graphJson;

    @Column(length = 16)
    private String source;

    @Column(nullable = false)
    private Instant createdAt = Instant.now();

    protected Evaluation() {
    }

    public Evaluation(String id, String jdDocumentId, String resultJson, String source) {
        this.id = id;
        this.jdDocumentId = jdDocumentId;
        this.resultJson = resultJson;
        this.source = source;
    }

    public String getId() { return id; }
    public String getJdDocumentId() { return jdDocumentId; }
    public String getResultJson() { return resultJson; }
    public String getGraphJson() { return graphJson; }
    public void setGraphJson(String graphJson) { this.graphJson = graphJson; }
    public String getSource() { return source; }
    public Instant getCreatedAt() { return createdAt; }
}
