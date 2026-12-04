package com.codenova.backend.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

/** One applicant gap analysis; resultJson holds the full API response. */
@Entity
@Table(name = "analyses")
public class Analysis {

    @Id
    @Column(length = 32)
    private String id;

    @Column(nullable = false, length = 32)
    private String cvDocumentId;

    @Column(nullable = false, length = 32)
    private String jdDocumentId;

    private int matchScore;

    @Column(columnDefinition = "JSON", nullable = false)
    private String resultJson;

    @Column(length = 16)
    private String source;

    @Column(nullable = false)
    private Instant createdAt = Instant.now();

    protected Analysis() {
    }

    public Analysis(String id, String cvDocumentId, String jdDocumentId, int matchScore, String resultJson, String source) {
        this.id = id;
        this.cvDocumentId = cvDocumentId;
        this.jdDocumentId = jdDocumentId;
        this.matchScore = matchScore;
        this.resultJson = resultJson;
        this.source = source;
    }

    public String getId() { return id; }
    public String getCvDocumentId() { return cvDocumentId; }
    public String getJdDocumentId() { return jdDocumentId; }
    public int getMatchScore() { return matchScore; }
    public String getResultJson() { return resultJson; }
    public String getSource() { return source; }
    public Instant getCreatedAt() { return createdAt; }
}
