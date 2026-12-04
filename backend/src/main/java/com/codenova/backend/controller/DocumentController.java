package com.codenova.backend.controller;

import com.codenova.backend.dto.DocumentDetailResponse;
import com.codenova.backend.dto.DocumentResponse;
import com.codenova.backend.dto.ExtractResponse;
import com.codenova.backend.service.DocumentService;
import com.codenova.backend.service.ExtractionService;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/documents")
public class DocumentController {

    private final DocumentService documents;
    private final ExtractionService extraction;

    public DocumentController(DocumentService documents, ExtractionService extraction) {
        this.documents = documents;
        this.extraction = extraction;
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<DocumentResponse> upload(@RequestParam("kind") String kind,
                                                   @RequestPart(name = "file", required = false) MultipartFile file,
                                                   @RequestParam(name = "text", required = false) String text) {
        return ResponseEntity.status(HttpStatus.CREATED).body(documents.upload(kind, file, text));
    }

    @GetMapping("/{id}")
    public DocumentDetailResponse get(@PathVariable String id) {
        return documents.get(id);
    }

    @PostMapping("/{id}/extract")
    public ExtractResponse extract(@PathVariable String id,
                                   @RequestParam(name = "force", defaultValue = "false") boolean force) {
        return extraction.extract(id, force);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable String id) {
        documents.delete(id);
        return ResponseEntity.noContent().build();
    }
}
