package com.codenova.backend.repository;

import com.codenova.backend.entity.Roadmap;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface RoadmapRepository extends JpaRepository<Roadmap, String> {

    List<Roadmap> findByAnalysisIdOrderByCreatedAtDesc(String analysisId);
}
