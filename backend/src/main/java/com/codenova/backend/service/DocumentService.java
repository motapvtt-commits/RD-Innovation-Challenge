package com.codenova.backend.service;

import com.codenova.backend.common.Ids;
import com.codenova.backend.common.JsonStore;
import com.codenova.backend.dto.DocumentDetailResponse;
import com.codenova.backend.dto.DocumentResponse;
import com.codenova.backend.entity.Document;
import com.codenova.backend.entity.DocumentKind;
import com.codenova.backend.error.ApiException;
import com.codenova.backend.error.ErrorCode;
import com.codenova.backend.repository.AnalysisRepository;
import com.codenova.backend.repository.DocumentRepository;
import com.codenova.backend.repository.EvaluationCandidateRepository;
import com.codenova.backend.repository.EvaluationRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;

/** Upload, read and delete CVs and job descriptions. */
@Service
public class DocumentService {

    private static final int PREVIEW_CHARS = 300;
    private static final int MIN_PASTED = 100;
    private static final int MAX_PASTED = 20_000;

    private final DocumentRepository documents;
    private final AnalysisRepository analyses;
    private final EvaluationRepository evaluations;
    private final EvaluationCandidateRepository candidates;
    private final ParsingService parsing;
    private final JsonStore json;

    public DocumentService(DocumentRepository documents, AnalysisRepository analyses, EvaluationRepository evaluations,
                           EvaluationCandidateRepository candidates, ParsingService parsing, JsonStore json) {
        this.documents = documents;
        this.analyses = analyses;
        this.evaluations = evaluations;
        this.candidates = candidates;
        this.parsing = parsing;
        this.json = json;
    }

    public DocumentResponse upload(String kindValue, MultipartFile file, String text) {
        DocumentKind kind = parseKind(kindValue);
        boolean hasFile = file != null;
        boolean hasText = text != null && !text.isBlank();
        if (hasFile == hasText) {
            throw ApiException.validation("Send either a file or text, not both");
        }
        ParsedText parsed;
        String filename = null;
        if (hasText) {
            if (kind == DocumentKind.CV) {
                throw ApiException.validation("Pasted text is only accepted for a JD");
            }
            if (text.length() < MIN_PASTED || text.length() > MAX_PASTED) {
                throw ApiException.validation("JD text must be 100–20000 characters");
            }
            parsed = parsing.fromPastedText(text, kind);
        } else {
            filename = file.getOriginalFilename();
            parsed = parsing.parse(filename, bytes(file), kind);
        }

        String hash = sha256(parsed.text());
        var existing = documents.findByKindAndTextHash(kind, hash);
        if (existing.isPresent()) {
            return toResponse(existing.get(), true, parsed.warnings());
        }
        Document document = new Document(Ids.newId("doc"), kind, filename, parsed.text(), hash);
        try {
            documents.save(document);
        } catch (DataIntegrityViolationException race) {
            Document winner = documents.findByKindAndTextHash(kind, hash).orElseThrow(() -> race);
            return toResponse(winner, true, parsed.warnings());
        }
        return toResponse(document, false, parsed.warnings());
    }

    public DocumentDetailResponse get(String id) {
        Document d = require(id, null);
        return new DocumentDetailResponse(d.getId(), d.getKind().name(), d.getFilename(), d.getCharCount(),
                preview(d.getText()), List.of(), json.readTree(d.getExtractedJson()));
    }

    public void delete(String id) {
        if (!documents.existsById(id)) {
            throw ApiException.notFound("Document", id);
        }
        if (analyses.existsByCvDocumentIdOrJdDocumentId(id, id) || evaluations.existsByJdDocumentId(id)
                || candidates.existsByCvDocumentId(id)) {
            throw new ApiException(ErrorCode.DOCUMENT_IN_USE, "Document is used by an analysis or evaluation");
        }
        documents.deleteById(id);
    }

    /** Loads a document, checking its kind unless {@code expected} is null. */
    public Document require(String id, DocumentKind expected) {
        Document document = documents.findById(id).orElseThrow(() -> ApiException.notFound("Document", id));
        if (expected != null && document.getKind() != expected) {
            throw ApiException.validation("Document " + id + " is a " + document.getKind() + ", expected a " + expected);
        }
        return document;
    }

    private static DocumentKind parseKind(String value) {
        if ("CV".equals(value)) {
            return DocumentKind.CV;
        }
        if ("JD".equals(value)) {
            return DocumentKind.JD;
        }
        throw ApiException.validation("kind must be CV or JD");
    }

    private static byte[] bytes(MultipartFile file) {
        try {
            return file.getBytes();
        } catch (IOException e) {
            throw new ApiException(ErrorCode.PARSE_FAILED, "Could not read this file. Is it corrupt?");
        }
    }

    private static DocumentResponse toResponse(Document d, boolean deduplicated, List<String> warnings) {
        return new DocumentResponse(d.getId(), d.getKind().name(), d.getFilename(), d.getCharCount(),
                preview(d.getText()), deduplicated, warnings);
    }

    private static String preview(String text) {
        return text.length() <= PREVIEW_CHARS ? text : text.substring(0, PREVIEW_CHARS);
    }

    static String sha256(String text) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
