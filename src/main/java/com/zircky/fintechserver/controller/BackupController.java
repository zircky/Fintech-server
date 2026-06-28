package com.zircky.fintechserver.controller;

import com.zircky.fintechserver.api.ApiModels.BackupDocument;
import com.zircky.fintechserver.service.BackupService;
import java.time.LocalDate;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/backups")
public class BackupController {
  private final BackupService service;

  @Autowired
  public BackupController(BackupService service) {
    this.service = service;
  }

  @GetMapping("/export")
  ResponseEntity<BackupDocument> exportBackup() {
    return ResponseEntity.ok()
        .header(HttpHeaders.CONTENT_DISPOSITION,
            "attachment; filename=\"fintech-backup-" + LocalDate.now() + ".json\"")
        .body(service.exportBackup());
  }

  @PostMapping("/import")
  ResponseEntity<Void> importBackup(@RequestBody BackupDocument backup) {
    service.importBackup(backup);
    return ResponseEntity.noContent().build();
  }
}
