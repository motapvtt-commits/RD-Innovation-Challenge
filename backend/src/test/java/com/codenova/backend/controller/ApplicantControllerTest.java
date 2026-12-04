package com.codenova.backend.controller;

import com.codenova.backend.dto.Meta;
import com.codenova.backend.dto.applicant.AnalysisRequest;
import com.codenova.backend.dto.applicant.AnalysisResponse;
import com.codenova.backend.dto.applicant.ExperienceGap;
import com.codenova.backend.dto.applicant.HaveItem;
import com.codenova.backend.dto.applicant.MissingItem;
import com.codenova.backend.service.GapAnalysisService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(ApplicantController.class)
class ApplicantControllerTest {

    @Autowired
    MockMvc mvc;

    @MockitoBean
    GapAnalysisService analyses;

    private static AnalysisResponse response() {
        return new AnalysisResponse("ana_1", "Senior Backend Engineer", 54, "Solid Python",
                List.of(new HaveItem("Python", "skill", "Django", "strong")),
                List.of(new MissingItem("AWS", "skill", "required", "high", "No cloud")),
                new ExperienceGap(5.0, 4.0), Meta.llm(1, 1000));
    }

    @Test
    void createReturns201() throws Exception {
        when(analyses.analyze(new AnalysisRequest("doc_a", "doc_b", false))).thenReturn(response());

        mvc.perform(post("/api/applicant/analyses").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"cvDocumentId\":\"doc_a\",\"jdDocumentId\":\"doc_b\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.analysisId").value("ana_1"))
                .andExpect(jsonPath("$.jdTitle").value("Senior Backend Engineer"))
                .andExpect(jsonPath("$.matchScore").value(54))
                .andExpect(jsonPath("$.have[0].requirement").value("Python"))
                .andExpect(jsonPath("$.missing[0].gapDetail").value("No cloud"))
                .andExpect(jsonPath("$.experienceGap.requiredYears").value(5.0))
                .andExpect(jsonPath("$.meta.source").value("llm"));
    }

    @Test
    void forceIsPassedThrough() throws Exception {
        when(analyses.analyze(new AnalysisRequest("doc_a", "doc_b", true))).thenReturn(response());

        mvc.perform(post("/api/applicant/analyses").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"cvDocumentId\":\"doc_a\",\"jdDocumentId\":\"doc_b\",\"force\":true}"))
                .andExpect(status().isCreated());
        verify(analyses).analyze(new AnalysisRequest("doc_a", "doc_b", true));
    }

    @Test
    void missingCvIdIs400() throws Exception {
        mvc.perform(post("/api/applicant/analyses").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"jdDocumentId\":\"doc_b\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));
    }

    @Test
    void getReturns200() throws Exception {
        when(analyses.get("ana_1")).thenReturn(response());

        mvc.perform(get("/api/applicant/analyses/ana_1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.analysisId").value("ana_1"));
    }
}
