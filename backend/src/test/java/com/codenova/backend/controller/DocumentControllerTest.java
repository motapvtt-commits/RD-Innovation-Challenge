package com.codenova.backend.controller;

import com.codenova.backend.dto.DocumentDetailResponse;
import com.codenova.backend.dto.ExtractResponse;
import com.codenova.backend.dto.Meta;
import com.codenova.backend.dto.DocumentResponse;
import com.codenova.backend.service.DocumentService;
import com.codenova.backend.service.ExtractionService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(DocumentController.class)
class DocumentControllerTest {

    @Autowired
    MockMvc mvc;

    @MockitoBean
    DocumentService documents;

    @MockitoBean
    ExtractionService extraction;

    @Test
    void uploadReturnsCreated() throws Exception {
        when(documents.upload(eq("CV"), any(), isNull())).thenReturn(
                new DocumentResponse("doc_1", "CV", "cv.txt", 250, "Senior Java developer", false, List.of()));

        mvc.perform(multipart("/api/documents")
                        .file(new MockMultipartFile("file", "cv.txt", "text/plain", "text".getBytes()))
                        .param("kind", "CV"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value("doc_1"))
                .andExpect(jsonPath("$.kind").value("CV"))
                .andExpect(jsonPath("$.filename").value("cv.txt"))
                .andExpect(jsonPath("$.charCount").value(250))
                .andExpect(jsonPath("$.preview").exists())
                .andExpect(jsonPath("$.deduplicated").value(false))
                .andExpect(jsonPath("$.warnings").isArray());
    }

    @Test
    void pastedJdIsPassedAsText() throws Exception {
        when(documents.upload(eq("JD"), isNull(), eq("We need a Java engineer"))).thenReturn(
                new DocumentResponse("doc_2", "JD", null, 23, "We need a Java engineer", false, List.of()));

        mvc.perform(multipart("/api/documents").param("kind", "JD").param("text", "We need a Java engineer"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.filename").isEmpty());
    }

    @Test
    void getReturnsProfileNullBeforeExtraction() throws Exception {
        when(documents.get("doc_1")).thenReturn(
                new DocumentDetailResponse("doc_1", "CV", "cv.txt", 250, "Senior", List.of(), null));

        mvc.perform(get("/api/documents/doc_1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value("doc_1"))
                .andExpect(jsonPath("$.profile").isEmpty())
                .andExpect(jsonPath("$.deduplicated").doesNotExist());
    }

    @Test
    void deleteReturnsNoContent() throws Exception {
        mvc.perform(delete("/api/documents/doc_1"))
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));
        verify(documents).delete("doc_1");
    }

    @Test
    void extractReturnsProfileAndMeta() throws Exception {
        when(extraction.extract("doc_1", false)).thenReturn(
                new ExtractResponse("doc_1", "CV", Map.of("skills", List.of()), Meta.llm(1, 900)));

        mvc.perform(post("/api/documents/doc_1/extract"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.documentId").value("doc_1"))
                .andExpect(jsonPath("$.kind").value("CV"))
                .andExpect(jsonPath("$.profile").exists())
                .andExpect(jsonPath("$.meta.source").value("llm"))
                .andExpect(jsonPath("$.meta.attempts").value(1));
    }

    @Test
    void extractForcePassesFlag() throws Exception {
        when(extraction.extract("doc_1", true)).thenReturn(
                new ExtractResponse("doc_1", "CV", Map.of(), Meta.llm(1, 900)));

        mvc.perform(post("/api/documents/doc_1/extract").param("force", "true"))
                .andExpect(status().isOk());
        verify(extraction).extract("doc_1", true);
    }
}
