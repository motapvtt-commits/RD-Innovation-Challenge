package com.codenova.backend.controller;

import com.codenova.backend.dto.LlmHealthResponse;
import com.codenova.backend.service.LlmHealthService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(HealthController.class)
class HealthControllerTest {

    @Autowired
    MockMvc mvc;

    @MockitoBean
    JdbcTemplate jdbc;

    @MockitoBean
    LlmHealthService llmHealth;

    @Test
    void llmHealthReturnsStatus() throws Exception {
        when(llmHealth.check()).thenReturn(new LlmHealthResponse("ok", "gemma4:26b", 2300L));
        mvc.perform(get("/api/health/llm"))
                .andExpect(status().isOk())
                .andExpect(content().json("{\"status\":\"ok\",\"model\":\"gemma4:26b\",\"latencyMs\":2300}"));
    }

    @Test
    void okWhenDatabaseAnswers() throws Exception {
        when(jdbc.queryForObject("SELECT 1", Integer.class)).thenReturn(1);
        mvc.perform(get("/api/health"))
                .andExpect(status().isOk())
                .andExpect(content().json("{\"status\":\"ok\",\"database\":\"ok\"}"));
    }

    @Test
    void degradedWhenDatabaseFails() throws Exception {
        when(jdbc.queryForObject("SELECT 1", Integer.class)).thenThrow(new DataAccessResourceFailureException("down"));
        mvc.perform(get("/api/health"))
                .andExpect(status().isOk())
                .andExpect(content().json("{\"status\":\"degraded\",\"database\":\"down\"}"));
    }
}
