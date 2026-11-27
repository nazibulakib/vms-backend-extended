package com.starkvms.vmsbackend.api.controller;

import com.starkvms.vmsbackend.api.dto.VehicleDocumentListResponse;
import com.starkvms.vmsbackend.api.dto.VehicleDocumentResponse;
import com.starkvms.vmsbackend.application.service.VehicleDocumentService;
import com.starkvms.vmsbackend.application.service.VehicleDocumentService.DocumentDownload;
import org.springframework.core.io.Resource;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;

@RestController
@RequestMapping("/vehicles/{vehicleId}/documents")
public class VehicleDocumentController {

    private final VehicleDocumentService documentService;

    public VehicleDocumentController(VehicleDocumentService documentService) {
        this.documentService = documentService;
    }

    @GetMapping
    public VehicleDocumentListResponse listDocuments(@PathVariable Long vehicleId) {
        return documentService.listDocuments(vehicleId);
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<VehicleDocumentResponse> uploadDocument(
            @PathVariable Long vehicleId,
            @RequestParam("file") MultipartFile file,
            @RequestParam("documentType") String documentType,
            @RequestParam(value = "expiryDate", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate expiryDate,
            @RequestParam(value = "notes", required = false) String notes) {
        VehicleDocumentResponse saved = documentService.uploadDocument(
                vehicleId, file, documentType, expiryDate, notes);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{documentId}/file")
                .buildAndExpand(saved.id())
                .toUri();
        return ResponseEntity.created(location).body(saved);
    }

    @GetMapping("/{documentId}/file")
    public ResponseEntity<Resource> downloadDocument(
            @PathVariable Long vehicleId,
            @PathVariable Long documentId,
            @RequestParam(defaultValue = "false") boolean download) {
        DocumentDownload fileData = documentService.loadDocumentFile(vehicleId, documentId);
        ContentDisposition disposition = (download
                ? ContentDisposition.attachment()
                : ContentDisposition.inline())
                .filename(fileData.originalFilename(), StandardCharsets.UTF_8)
                .build();

        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(fileData.contentType()))
                .contentLength(fileData.fileSize())
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .header("X-Content-Type-Options", "nosniff")
                .body(fileData.resource());
    }

    @DeleteMapping("/{documentId}")
    public ResponseEntity<Void> deleteDocument(@PathVariable Long vehicleId,
                                               @PathVariable Long documentId) {
        documentService.deleteDocument(vehicleId, documentId);
        return ResponseEntity.noContent().build();
    }
}
