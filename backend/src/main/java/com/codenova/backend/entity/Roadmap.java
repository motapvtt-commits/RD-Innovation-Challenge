package com.codenova.backend.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

/** One learning roadmap for an analysis; resultJson holds the full API response. */
@Entity
@Table(name = "roadmaps")
public class Roadmap {

    @Id
    @Column(length = 32)
    private String id;

    @Column(nullable = false, length = 32)
    private String analysisId;

    private int timeframeWeeks;

    @Column(length = 32)
    private String timeframeLabel;

    private int hoursPerWeek;

    @Column(columnDefinition = "JSON", nullable = false)
    private String resultJson;

    @Column(length = 16)
    private String source;

    @Column(nullable = false)
    private Instant createdAt = Instant.now();

    protected Roadmap() {
    }

    public Roadmap(String id, String analysisId, int timeframeWeeks, String timeframeLabel, int hoursPerWeek,
                   String resultJson, String source) {
        this.id = id;
        this.analysisId = analysisId;
        this.timeframeWeeks = timeframeWeeks;
        this.timeframeLabel = timeframeLabel;
        this.hoursPerWeek = hoursPerWeek;
        this.resultJson = resultJson;
        this.source = source;
    }

    public String getId() { return id; }
    public String getAnalysisId() { return analysisId; }
    public int getTimeframeWeeks() { return timeframeWeeks; }
    public String getTimeframeLabel() { return timeframeLabel; }
    public int getHoursPerWeek() { return hoursPerWeek; }
    public String getResultJson() { return resultJson; }
    public String getSource() { return source; }
    public Instant getCreatedAt() { return createdAt; }
}
