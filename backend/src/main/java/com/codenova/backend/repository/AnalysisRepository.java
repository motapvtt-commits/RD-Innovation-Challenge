package com.codenova.backend.repository;

import com.codenova.backend.entity.Analysis;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AnalysisRepository extends JpaRepository<Analysis, String> {

    boolean existsByCvDocumentIdOrJdDocumentId(String cvDocumentId, String jdDocumentId);
}
