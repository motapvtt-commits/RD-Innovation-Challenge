package com.codenova.backend.repository;

import com.codenova.backend.entity.LlmCache;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LlmCacheRepository extends JpaRepository<LlmCache, String> {
}
