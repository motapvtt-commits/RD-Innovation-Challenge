package com.codenova.backend.controller;

import com.codenova.backend.dto.LlmHealthResponse;
import com.codenova.backend.service.LlmHealthService;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/health")
public class HealthController {

    private final JdbcTemplate jdbc;
    private final LlmHealthService llmHealth;

    public HealthController(JdbcTemplate jdbc, LlmHealthService llmHealth) {
        this.jdbc = jdbc;
        this.llmHealth = llmHealth;
    }

    /** Always 200, so the frontend can show a degraded state instead of an error. */
    @GetMapping
    public Map<String, String> health() {
        try {
            jdbc.queryForObject("SELECT 1", Integer.class);
            return Map.of("status", "ok", "database", "ok");
        } catch (DataAccessException ex) {
            return Map.of("status", "degraded", "database", "down");
        }
    }

    @GetMapping("/llm")
    public LlmHealthResponse llm() {
        return llmHealth.check();
    }
}
