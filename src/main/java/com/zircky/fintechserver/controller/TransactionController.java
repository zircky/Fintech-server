package com.zircky.fintechserver.controller;

import com.zircky.fintechserver.api.ApiModels.PageResponse;
import com.zircky.fintechserver.api.ApiModels.TransactionRequest;
import com.zircky.fintechserver.api.ApiModels.TransactionResponse;
import com.zircky.fintechserver.api.ApiModels.TransactionType;
import com.zircky.fintechserver.service.TransactionService;
import jakarta.validation.Valid;
import java.net.URI;
import java.time.Instant;
import java.util.UUID;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/transactions")
public class TransactionController {
  private final TransactionService service;

  public TransactionController(TransactionService service) {
    this.service = service;
  }

  @GetMapping
  PageResponse<TransactionResponse> list(
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to,
      @RequestParam(required = false) TransactionType type,
      @RequestParam(required = false) UUID categoryId,
      @RequestParam(required = false) UUID walletId,
      @RequestParam(defaultValue = "0") int page,
      @RequestParam(defaultValue = "50") int size,
      @RequestParam(defaultValue = "desc") String direction) {
    return service.transactions(from, to, type, categoryId, walletId, page, size, direction);
  }

  @GetMapping("/{id}")
  TransactionResponse get(@PathVariable UUID id) {
    return service.transaction(id);
  }

  @PostMapping
  ResponseEntity<TransactionResponse> create(@Valid @RequestBody TransactionRequest request) {
    TransactionResponse response = service.createTransaction(request);
    return ResponseEntity.created(URI.create("/api/v1/transactions/" + response.id())).body(response);
  }

  @PutMapping("/{id}")
  TransactionResponse update(
      @PathVariable UUID id, @Valid @RequestBody TransactionRequest request) {
    return service.updateTransaction(id, request);
  }

  @DeleteMapping("/{id}")
  ResponseEntity<Void> delete(@PathVariable UUID id) {
    service.deleteTransaction(id);
    return ResponseEntity.noContent().build();
  }
}
