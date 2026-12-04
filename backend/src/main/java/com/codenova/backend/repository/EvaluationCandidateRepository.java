package com.codenova.backend.repository;

import com.codenova.backend.entity.EvaluationCandidate;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface EvaluationCandidateRepository extends JpaRepository<EvaluationCandidate, String> {

    boolean existsByCvDocumentId(String cvDocumentId);

    List<EvaluationCandidate> findByEvaluationIdOrderByRankPosition(String evaluationId);
}
