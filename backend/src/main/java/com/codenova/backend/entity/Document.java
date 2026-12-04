package com.codenova.backend.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.time.Instant;

/** An uploaded CV or JD: only the extracted text is stored, never the file. */
@Entity
@Table(name = "documents", uniqueConstraints = @UniqueConstraint(columnNames = {"kind", "text_hash"}))
public class Document {

    @Id
    @Column(length = 32)
    private String id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 4)
    private DocumentKind kind;

    private String filename;

    @Column(columnDefinition = "LONGTEXT", nullable = false)
    private String text;

    @Column(length = 64, nullable = false)
    private String textHash;

    private int charCount;

    @Column(columnDefinition = "JSON")
    private String extractedJson;

    @Column(length = 16)
    private String extractionSource;

    @Column(nullable = false)
    private Instant createdAt = Instant.now();

    protected Document() {
    }

    public Document(String id, DocumentKind kind, String filename, String text, String textHash) {
        this.id = id;
        this.kind = kind;
        this.filename = filename;
        this.text = text;
        this.textHash = textHash;
        this.charCount = text.length();
    }

    public String getId() { return id; }
    public DocumentKind getKind() { return kind; }
    public String getFilename() { return filename; }
    public String getText() { return text; }
    public String getTextHash() { return textHash; }
    public int getCharCount() { return charCount; }
    public String getExtractedJson() { return extractedJson; }
    public void setExtractedJson(String extractedJson) { this.extractedJson = extractedJson; }
    public String getExtractionSource() { return extractionSource; }
    public void setExtractionSource(String extractionSource) { this.extractionSource = extractionSource; }
    public Instant getCreatedAt() { return createdAt; }
}
