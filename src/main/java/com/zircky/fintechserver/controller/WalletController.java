package com.zircky.fintechserver.controller;

import com.zircky.fintechserver.api.ApiModels.WalletRequest;
import com.zircky.fintechserver.api.ApiModels.WalletResponse;
import com.zircky.fintechserver.service.WalletService;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/wallets")
public class WalletController {
  private final WalletService service;

  public WalletController(WalletService service) {
    this.service = service;
  }

  @GetMapping
  List<WalletResponse> list(
      @RequestParam(defaultValue = "false") boolean includeArchived) {
    return service.wallets(includeArchived);
  }

  @PostMapping
  ResponseEntity<WalletResponse> create(@Valid @RequestBody WalletRequest request) {
    WalletResponse response = service.createWallet(request);
    return ResponseEntity.created(URI.create("/api/v1/wallets/" + response.id())).body(response);
  }

  @PutMapping("/{id}")
  WalletResponse update(@PathVariable UUID id, @Valid @RequestBody WalletRequest request) {
    return service.updateWallet(id, request);
  }

  @PatchMapping("/{id}/archive")
  WalletResponse archive(@PathVariable UUID id) {
    return service.setWalletArchived(id, true);
  }

  @PatchMapping("/{id}/restore")
  WalletResponse restore(@PathVariable UUID id) {
    return service.setWalletArchived(id, false);
  }

  @DeleteMapping("/{id}")
  ResponseEntity<Void> delete(@PathVariable UUID id) {
    service.deleteWallet(id);
    return ResponseEntity.noContent().build();
  }
}
