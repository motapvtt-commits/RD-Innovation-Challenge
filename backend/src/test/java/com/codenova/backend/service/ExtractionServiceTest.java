package com.codenova.backend.service;

import com.codenova.backend.common.JsonStore;
import com.codenova.backend.dto.ExtractResponse;
import com.codenova.backend.dto.Meta;
import com.codenova.backend.dto.profile.CvProfile;
import com.codenova.backend.dto.profile.CvSkill;
import com.codenova.backend.dto.profile.JdProfile;
import com.codenova.backend.dto.profile.JdSkill;
import com.codenova.backend.entity.Document;
import com.codenova.backend.entity.DocumentKind;
import com.codenova.backend.fallback.FallbackExtractor;
import com.codenova.backend.fallback.SkillDictionary;
import com.codenova.backend.llm.LlmException;
import com.codenova.backend.llm.LlmResult;
import com.codenova.backend.llm.LlmService;
import com.codenova.backend.llm.Task;
import com.codenova.backend.repository.DocumentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import tools.jackson.databind.json.JsonMapper;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ExtractionServiceTest {

    private static final String CV_TEXT = "Jane Doe. Backend developer with 5+ years of experience. "
            + "Built REST services with Python, Django and AWS. ".repeat(5);
    private static final String JD_TEXT = "Senior Backend Engineer\nRequirements: Java, Spring Boot\nNice to have: Kubernetes\n"
            + "5 years experience. We build payment systems for banks around the world.";

    private DocumentService documents;
    private DocumentRepository repository;
    private LlmService llm;
    private final JsonStore json = new JsonStore(JsonMapper.builder().build());
    private ExtractionService service;
    private Document cvDoc;
    private Document jdDoc;

    @BeforeEach
    void setUp() {
        documents = mock(DocumentService.class);
        repository = mock(DocumentRepository.class);
        llm = mock(LlmService.class);
        SkillDictionary dictionary = new SkillDictionary();
        service = new ExtractionService(documents, repository, llm, json,
                new FallbackExtractor(dictionary, new SkillMatcher(dictionary)), dictionary);
        cvDoc = new Document("doc_1", DocumentKind.CV, "cv.txt", CV_TEXT, "h1");
        jdDoc = new Document("doc_2", DocumentKind.JD, null, JD_TEXT, "h2");
        when(documents.require(eq("doc_1"), isNull())).thenReturn(cvDoc);
        when(documents.require(eq("doc_2"), isNull())).thenReturn(jdDoc);
    }

    private static CvProfile cv(CvSkill... skills) {
        return new CvProfile("Jane", "Backend developer", 5.0, List.of(skills), List.of(), List.of(), List.of(), "Backend dev");
    }

    private void llmReturnsCv(CvProfile profile) {
        when(llm.callJson(eq(Task.CV_EXTRACT), anyString(), eq(CvProfile.class), anyBoolean()))
                .thenReturn(new LlmResult<>(profile, Meta.llm(1, 900)));
    }

    @Test
    void storedProfileReturnedAsCache() {
        cvDoc.setExtractedJson(json.write(cv(new CvSkill("Python", "language", 5.0, "Django APIs"))));
        cvDoc.setExtractionSource("llm");

        ExtractResponse response = service.extract("doc_1", false);

        assertThat(response.meta().source()).isEqualTo("cache");
        assertThat(response.documentId()).isEqualTo("doc_1");
        assertThat(response.kind()).isEqualTo("CV");
        assertThat(((CvProfile) response.profile()).skills()).extracting(CvSkill::name).containsExactly("Python");
        verify(llm, never()).callJson(any(), anyString(), any(), anyBoolean());
    }

    @Test
    void callsLlmAndSaves() {
        llmReturnsCv(cv(new CvSkill("Python", "language", 5.0, "Django APIs")));

        ExtractResponse response = service.extract("doc_1", false);

        assertThat(response.meta().source()).isEqualTo("llm");
        verify(repository).save(cvDoc);
        assertThat(cvDoc.getExtractionSource()).isEqualTo("llm");
        assertThat(cvDoc.getExtractedJson()).contains("Python");
        ArgumentCaptor<String> user = ArgumentCaptor.forClass(String.class);
        verify(llm).callJson(eq(Task.CV_EXTRACT), user.capture(), eq(CvProfile.class), eq(false));
        assertThat(user.getValue()).startsWith("Extract the CV below.\n<<<CV\n").endsWith("\nCV>>>").contains("Django");
    }

    @Test
    void jdUsesJdPrompt() {
        when(llm.callJson(eq(Task.JD_EXTRACT), anyString(), eq(JdProfile.class), anyBoolean()))
                .thenReturn(new LlmResult<>(new JdProfile("Backend Engineer", "senior", "Fintech", 5.0,
                        List.of(new JdSkill("Java", "language", "required")), List.of(), List.of(), List.of()),
                        Meta.llm(1, 500)));

        ExtractResponse response = service.extract("doc_2", false);

        assertThat(response.kind()).isEqualTo("JD");
        ArgumentCaptor<String> user = ArgumentCaptor.forClass(String.class);
        verify(llm).callJson(eq(Task.JD_EXTRACT), user.capture(), eq(JdProfile.class), eq(false));
        assertThat(user.getValue()).startsWith("<<<JD\n").endsWith("\nJD>>>");
    }

    @Test
    void deduplicatesSkills() {
        llmReturnsCv(cv(new CvSkill("React", "framework", 3.0, "SPA"), new CvSkill("ReactJS", "framework", 2.0, "dashboards")));

        CvProfile profile = (CvProfile) service.extract("doc_1", false).profile();

        assertThat(profile.skills()).extracting(CvSkill::name).containsExactly("React");
    }

    @Test
    void capsSkillsAt30ForCv() {
        CvSkill[] many = IntStream.range(0, 40).mapToObj(i -> new CvSkill("Skill " + i, "other", null, "x")).toArray(CvSkill[]::new);
        llmReturnsCv(cv(many));

        CvProfile profile = (CvProfile) service.extract("doc_1", false).profile();

        assertThat(profile.skills()).hasSize(30);
    }

    @Test
    void clampsYears() {
        llmReturnsCv(cv(new CvSkill("Python", "LANGUAGE", 99.0, "x")));

        CvSkill skill = ((CvProfile) service.extract("doc_1", false).profile()).skills().get(0);

        assertThat(skill.years()).isEqualTo(50.0);
        assertThat(skill.category()).isEqualTo("language");
    }

    @Test
    void fallsBackWhenLlmFails() {
        when(llm.callJson(any(), anyString(), any(), anyBoolean()))
                .thenThrow(new LlmException(LlmException.Kind.UNAVAILABLE, "down", 3));

        ExtractResponse response = service.extract("doc_1", false);

        assertThat(response.meta().source()).isEqualTo("fallback");
        assertThat(response.meta().attempts()).isEqualTo(3);
        assertThat(response.meta().warnings().get(0)).startsWith("AI analysis unavailable");
        assertThat(((CvProfile) response.profile()).skills()).extracting(CvSkill::name).contains("Python", "Django", "AWS");
        assertThat(cvDoc.getExtractionSource()).isEqualTo("fallback");
        verify(repository).save(cvDoc);
    }

    @Test
    void forceCallsLlmAgain() {
        cvDoc.setExtractedJson(json.write(cv(new CvSkill("Python", "language", 5.0, "x"))));
        cvDoc.setExtractionSource("llm");
        llmReturnsCv(cv(new CvSkill("Go", "language", 1.0, "x")));

        ExtractResponse response = service.extract("doc_1", true);

        verify(llm).callJson(eq(Task.CV_EXTRACT), anyString(), eq(CvProfile.class), eq(true));
        assertThat(response.meta().source()).isEqualTo("llm");
    }

    @Test
    void storedFallbackProfileIsRetried() {
        cvDoc.setExtractedJson(json.write(cv(new CvSkill("Python", "language", null, "Mentioned in the CV"))));
        cvDoc.setExtractionSource("fallback");
        llmReturnsCv(cv(new CvSkill("Python", "language", 5.0, "Django APIs")));

        ExtractResponse response = service.extract("doc_1", false);

        assertThat(response.meta().source()).isEqualTo("llm");
    }

    @Test
    void llmCacheHitIsStoredAsLlm() {
        when(llm.callJson(eq(Task.CV_EXTRACT), anyString(), eq(CvProfile.class), anyBoolean()))
                .thenReturn(new LlmResult<>(cv(new CvSkill("Python", "language", 5.0, "x")), Meta.cache()));

        service.extract("doc_1", false);

        assertThat(cvDoc.getExtractionSource()).isEqualTo("llm");
    }

    @Test
    void ensureCvReturnsStoredProfileWithoutWarnings() {
        cvDoc.setExtractedJson(json.write(cv(new CvSkill("Python", "language", 5.0, "x"))));
        cvDoc.setExtractionSource("llm");
        List<String> warnings = new ArrayList<>();

        CvProfile profile = service.ensureCv(cvDoc, warnings);

        assertThat(profile.skills()).hasSize(1);
        assertThat(warnings).isEmpty();
        verify(llm, never()).callJson(any(), anyString(), any(), anyBoolean());
    }

    @Test
    void ensureJdWarnsWhenExtractionFallsBack() {
        when(llm.callJson(any(), anyString(), any(), anyBoolean()))
                .thenThrow(new LlmException(LlmException.Kind.UNAVAILABLE, "down", 3));
        List<String> warnings = new ArrayList<>();

        JdProfile profile = service.ensureJd(jdDoc, warnings);

        assertThat(profile.skills()).extracting(JdSkill::name).contains("Java", "Kubernetes");
        assertThat(warnings).containsExactly("Used rule-based extraction for doc_2");
    }

    @Test
    void ensureCvNamesFileInWarning() {
        when(llm.callJson(any(), anyString(), any(), anyBoolean()))
                .thenThrow(new LlmException(LlmException.Kind.UNAVAILABLE, "down", 3));
        List<String> warnings = new ArrayList<>();

        service.ensureCv(cvDoc, warnings);

        assertThat(warnings).containsExactly("Used rule-based extraction for cv.txt");
    }
}
