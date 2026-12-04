package com.codenova.backend.service;

import com.codenova.backend.common.JsonStore;
import com.codenova.backend.dto.DocumentResponse;
import com.codenova.backend.entity.Document;
import com.codenova.backend.entity.DocumentKind;
import com.codenova.backend.error.ApiException;
import com.codenova.backend.error.ErrorCode;
import com.codenova.backend.repository.AnalysisRepository;
import com.codenova.backend.repository.DocumentRepository;
import com.codenova.backend.repository.EvaluationCandidateRepository;
import com.codenova.backend.repository.EvaluationRepository;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockMultipartFile;
import tools.jackson.databind.json.JsonMapper;

import java.nio.charset.StandardCharsets;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class DocumentServiceTest {

    private static final String CV_TEXT = "Senior Java developer with six years of experience building REST APIs "
            + "with Spring Boot, MySQL and Docker. Led a team of four engineers, introduced automated testing and "
            + "continuous delivery, and migrated a monolith to services running on AWS. " + "More detail. ".repeat(30);

    private DocumentRepository documents;
    private AnalysisRepository analyses;
    private EvaluationRepository evaluations;
    private EvaluationCandidateRepository candidates;
    private DocumentService service;

    @BeforeEach
    void setUp() {
        documents = mock(DocumentRepository.class);
        analyses = mock(AnalysisRepository.class);
        evaluations = mock(EvaluationRepository.class);
        candidates = mock(EvaluationCandidateRepository.class);
        when(documents.findByKindAndTextHash(any(), anyString())).thenReturn(Optional.empty());
        when(documents.save(any(Document.class))).thenAnswer(inv -> inv.getArgument(0));
        service = new DocumentService(documents, analyses, evaluations, candidates, new ParsingService(),
                new JsonStore(JsonMapper.builder().build()));
    }

    @Test
    void uploadCvFileSavesDocument() {
        DocumentResponse response = service.upload("CV", file("cv.txt", CV_TEXT), null);

        assertThat(response.id()).matches("^doc_[0-9a-f]{10}$");
        assertThat(response.kind()).isEqualTo("CV");
        assertThat(response.filename()).isEqualTo("cv.txt");
        assertThat(response.charCount()).isEqualTo(CV_TEXT.strip().length());
        assertThat(response.preview()).hasSizeLessThanOrEqualTo(300).startsWith("Senior Java developer");
        assertThat(response.deduplicated()).isFalse();
        ArgumentCaptor<Document> saved = ArgumentCaptor.forClass(Document.class);
        verify(documents).save(saved.capture());
        assertThat(saved.getValue().getTextHash()).matches("^[0-9a-f]{64}$");
    }

    @Test
    void sameTextTwiceIsDeduplicated() {
        Document existing = new Document("doc_0123456789", DocumentKind.CV, "first.txt", CV_TEXT.strip(), "hash");
        when(documents.findByKindAndTextHash(eq(DocumentKind.CV), anyString())).thenReturn(Optional.of(existing));

        DocumentResponse response = service.upload("CV", file("again.txt", CV_TEXT), null);

        assertThat(response.id()).isEqualTo("doc_0123456789");
        assertThat(response.deduplicated()).isTrue();
        verify(documents, never()).save(any());
    }

    @Test
    void uploadPastedJd() {
        DocumentResponse response = service.upload("JD", null, "We need a Java engineer. ".repeat(6));
        assertThat(response.kind()).isEqualTo("JD");
        assertThat(response.filename()).isNull();
    }

    @Test
    void pastedTextForCvRejected() {
        expectCode(() -> service.upload("CV", null, CV_TEXT), ErrorCode.VALIDATION_ERROR);
    }

    @Test
    void bothFileAndTextRejected() {
        expectCode(() -> service.upload("JD", file("jd.txt", CV_TEXT), CV_TEXT), ErrorCode.VALIDATION_ERROR);
    }

    @Test
    void neitherFileNorTextRejected() {
        expectCode(() -> service.upload("JD", null, "  "), ErrorCode.VALIDATION_ERROR);
    }

    @Test
    void lowercaseKindRejected() {
        expectCode(() -> service.upload("cv", file("cv.txt", CV_TEXT), null), ErrorCode.VALIDATION_ERROR);
    }

    @Test
    void pastedJdLengthLimits() {
        expectCode(() -> service.upload("JD", null, "j".repeat(99)), ErrorCode.VALIDATION_ERROR);
        expectCode(() -> service.upload("JD", null, "j".repeat(20_001)), ErrorCode.VALIDATION_ERROR);
        assertThat(service.upload("JD", null, "j".repeat(100)).charCount()).isEqualTo(100);
        assertThat(service.upload("JD", null, "k".repeat(20_000)).warnings())
                .containsExactly("Text truncated to 8000 characters");
    }

    @Test
    void deleteInUseRejected() {
        when(documents.existsById("doc_1")).thenReturn(true);
        when(analyses.existsByCvDocumentIdOrJdDocumentId("doc_1", "doc_1")).thenReturn(true);
        expectCode(() -> service.delete("doc_1"), ErrorCode.DOCUMENT_IN_USE);
        verify(documents, never()).deleteById(any());
    }

    @Test
    void deleteUnknownIsNotFound() {
        when(documents.existsById("doc_1")).thenReturn(false);
        expectCode(() -> service.delete("doc_1"), ErrorCode.NOT_FOUND);
    }

    @Test
    void deleteUnusedDeletes() {
        when(documents.existsById("doc_1")).thenReturn(true);
        service.delete("doc_1");
        verify(documents).deleteById("doc_1");
    }

    @Test
    void requireWrongKindRejected() {
        Document cv = new Document("doc_1", DocumentKind.CV, "cv.txt", CV_TEXT, "hash");
        when(documents.findById("doc_1")).thenReturn(Optional.of(cv));
        assertThatThrownBy(() -> service.require("doc_1", DocumentKind.JD))
                .isInstanceOf(ApiException.class)
                .hasMessage("Document doc_1 is a CV, expected a JD")
                .extracting("code").isEqualTo(ErrorCode.VALIDATION_ERROR);
        assertThat(service.require("doc_1", null)).isSameAs(cv);
    }

    private static MockMultipartFile file(String name, String content) {
        return new MockMultipartFile("file", name, "text/plain", content.getBytes(StandardCharsets.UTF_8));
    }

    private static void expectCode(ThrowingCallable call, ErrorCode code) {
        assertThatThrownBy(call).isInstanceOf(ApiException.class).extracting("code").isEqualTo(code);
    }
}
