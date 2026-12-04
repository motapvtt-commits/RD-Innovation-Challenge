package com.codenova.backend.repository;

import com.codenova.backend.entity.Document;
import com.codenova.backend.entity.DocumentKind;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface DocumentRepository extends JpaRepository<Document, String> {

    Optional<Document> findByKindAndTextHash(DocumentKind kind, String textHash);
}
