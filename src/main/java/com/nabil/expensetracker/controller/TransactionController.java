package com.nabil.expensetracker.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.nabil.expensetracker.dto.TransactionRequest;
import com.nabil.expensetracker.dto.TransactionResponse;
import com.nabil.expensetracker.model.CategoryType;
import com.nabil.expensetracker.service.MinioService;
import com.nabil.expensetracker.service.TransactionService;
import jakarta.validation.Valid;
import org.springframework.core.io.InputStreamResource;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.InputStream;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

@RestController
@RequestMapping("/transactions")
public class TransactionController {

    private final TransactionService transactionService;
    private final MinioService minioService;
    private final ObjectMapper objectMapper;

    public TransactionController(TransactionService transactionService, MinioService minioService, ObjectMapper objectMapper) {
        this.transactionService = transactionService;
        this.minioService = minioService;
        this.objectMapper = objectMapper;
    }

    @GetMapping
    public ResponseEntity<Page<TransactionResponse>> getTransactions(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @RequestParam(required = false) CategoryType type,
            @RequestParam(required = false) UUID categoryId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "transactionDate,desc") String sort) {

        String[] sortParams = sort.split(",");
        Sort.Direction direction = Sort.Direction.fromString(sortParams[1]);
        Pageable pageable = PageRequest.of(page, size, Sort.by(direction, sortParams[0]));

        return ResponseEntity.ok(transactionService.getTransactions(startDate, endDate, type, categoryId, pageable));
    }

    @GetMapping("/{id}")
    public ResponseEntity<TransactionResponse> getTransactionById(@PathVariable UUID id) {
        return ResponseEntity.ok(transactionService.getTransactionById(id));
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<TransactionResponse> createTransaction(
            @RequestPart("transaction") String transactionJson,
            @RequestPart(value = "receipt", required = false) MultipartFile receiptFile) throws Exception {
        
        TransactionRequest request = objectMapper.readValue(transactionJson, TransactionRequest.class);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(transactionService.createTransaction(request, receiptFile));
    }

    @PutMapping(value = "/{id}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<TransactionResponse> updateTransaction(
            @PathVariable UUID id,
            @RequestPart("transaction") String transactionJson,
            @RequestPart(value = "receipt", required = false) MultipartFile receiptFile) throws Exception {

        TransactionRequest request = objectMapper.readValue(transactionJson, TransactionRequest.class);
        return ResponseEntity.ok(transactionService.updateTransaction(id, request, receiptFile));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteTransaction(@PathVariable UUID id) {
        transactionService.deleteTransaction(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/receipts/{fileName}")
    public ResponseEntity<InputStreamResource> downloadReceipt(@PathVariable String fileName) {
        InputStream fileStream = minioService.downloadFile(fileName);
        InputStreamResource resource = new InputStreamResource(fileStream);

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"" + fileName + "\"")
                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                .body(resource);
    }
}
