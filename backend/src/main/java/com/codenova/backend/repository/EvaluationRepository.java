package com.codenova.backend.repository;

import com.codenova.backend.entity.Evaluation;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EvaluationRepository extends JpaRepository<Evaluation, String> {

    boolean existsByJdDocumentId(String jdDocumentId);
}
