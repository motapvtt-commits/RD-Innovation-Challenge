package com.codenova.backend.controller;

import org.springframework.core.io.ClassPathResource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;

/**
 * Temporary endpoints that return the sample JSON from docs/BACKEND.md §5, so the frontend can integrate early.
 * Each real controller replaces its stubs; Spring refuses to start with two handlers for one path.
 */
@RestController
public class StubController {

    @GetMapping("/api/health/llm")
    ResponseEntity<String> llmHealth() {
        return stub("health-llm.json", HttpStatus.OK);
    }

    @PostMapping("/api/documents")
    ResponseEntity<String> upload() {
        return stub("document.json", HttpStatus.CREATED);
    }

    @GetMapping("/api/documents/{id}")
    ResponseEntity<String> document(@PathVariable String id) {
        return stub("document-detail.json", HttpStatus.OK);
    }

    @PostMapping("/api/documents/{id}/extract")
    ResponseEntity<String> extract(@PathVariable String id) {
        return stub("extract.json", HttpStatus.OK);
    }

    @DeleteMapping("/api/documents/{id}")
    ResponseEntity<Void> delete(@PathVariable String id) {
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/api/applicant/analyses")
    ResponseEntity<String> analyze() {
        return stub("analysis.json", HttpStatus.CREATED);
    }

    @GetMapping("/api/applicant/analyses/{id}")
    ResponseEntity<String> analysis(@PathVariable String id) {
        return stub("analysis.json", HttpStatus.OK);
    }

    @PostMapping("/api/applicant/analyses/{id}/roadmaps")
    ResponseEntity<String> createRoadmap(@PathVariable String id) {
        return stub("roadmap.json", HttpStatus.CREATED);
    }

    @GetMapping("/api/applicant/analyses/{id}/roadmaps")
    ResponseEntity<String> roadmaps(@PathVariable String id) {
        return stub("roadmaps.json", HttpStatus.OK);
    }

    @PostMapping("/api/recruiter/evaluations")
    ResponseEntity<String> evaluate() {
        return stub("evaluation.json", HttpStatus.CREATED);
    }

    @GetMapping("/api/recruiter/evaluations/{id}")
    ResponseEntity<String> evaluation(@PathVariable String id) {
        return stub("evaluation.json", HttpStatus.OK);
    }

    @PostMapping("/api/recruiter/evaluations/{id}/graph")
    ResponseEntity<String> buildGraph(@PathVariable String id) {
        return stub("graph.json", HttpStatus.CREATED);
    }

    @GetMapping("/api/recruiter/evaluations/{id}/graph")
    ResponseEntity<String> graph(@PathVariable String id) {
        return stub("graph.json", HttpStatus.OK);
    }

    private ResponseEntity<String> stub(String file, HttpStatus status) {
        try {
            String body = new ClassPathResource("stubs/" + file).getContentAsString(StandardCharsets.UTF_8);
            return ResponseEntity.status(status).contentType(MediaType.APPLICATION_JSON).body(body);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
