package com.codenova.backend.controller;

import com.codenova.backend.dto.applicant.AnalysisRequest;
import com.codenova.backend.dto.applicant.AnalysisResponse;
import com.codenova.backend.service.GapAnalysisService;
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
@RequestMapping("/api/applicant/analyses")
public class ApplicantController {

    private final GapAnalysisService analyses;

    public ApplicantController(GapAnalysisService analyses) {
        this.analyses = analyses;
    }

    @PostMapping
    public ResponseEntity<AnalysisResponse> analyze(@Valid @RequestBody AnalysisRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(analyses.analyze(request));
    }

    @GetMapping("/{id}")
    public AnalysisResponse get(@PathVariable String id) {
        return analyses.get(id);
    }
}
