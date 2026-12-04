package com.codenova.backend.controller;

import com.codenova.backend.dto.recruiter.EvaluationRequest;
import com.codenova.backend.dto.recruiter.EvaluationResponse;
import com.codenova.backend.dto.recruiter.GraphResponse;
import com.codenova.backend.service.EvaluationService;
import com.codenova.backend.service.GraphService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/recruiter/evaluations")
public class RecruiterController {

    private final EvaluationService evaluations;
    private final GraphService graphs;

    public RecruiterController(EvaluationService evaluations, GraphService graphs) {
        this.evaluations = evaluations;
        this.graphs = graphs;
    }

    @PostMapping
    public ResponseEntity<EvaluationResponse> evaluate(@Valid @RequestBody EvaluationRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(evaluations.evaluate(request));
    }

    @GetMapping("/{id}")
    public EvaluationResponse get(@PathVariable String id) {
        return evaluations.get(id);
    }

    @PostMapping("/{id}/graph")
    public ResponseEntity<GraphResponse> buildGraph(@PathVariable String id) {
        return ResponseEntity.status(HttpStatus.CREATED).body(graphs.build(id));
    }

    @GetMapping("/{id}/graph")
    public GraphResponse graph(@PathVariable String id) {
        return graphs.get(id);
    }
}
