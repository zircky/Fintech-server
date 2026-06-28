package com.zircky.fintechserver.controller;

import com.zircky.fintechserver.api.ApiModels.SettingsRequest;
import com.zircky.fintechserver.api.ApiModels.SettingsResponse;
import com.zircky.fintechserver.service.SettingsService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/settings")
public class SettingsController {
  private final SettingsService service;

  public SettingsController(SettingsService service) {
    this.service = service;
  }

  @GetMapping
  SettingsResponse get() {
    return service.settings();
  }

  @PutMapping
  SettingsResponse update(@Valid @RequestBody SettingsRequest request) {
    return service.updateSettings(request);
  }
}
