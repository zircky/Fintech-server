package com.zircky.fintechserver.controller;

import com.zircky.fintechserver.api.ApiModels.DashboardResponse;
import com.zircky.fintechserver.api.ApiModels.MonthlyStatisticsResponse;
import com.zircky.fintechserver.service.ReportingService;
import java.time.YearMonth;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class ReportingController {
  private final ReportingService service;

  public ReportingController(ReportingService service) {
    this.service = service;
  }

  @GetMapping("/dashboard")
  DashboardResponse dashboard() {
    return service.dashboard();
  }

  @GetMapping("/statistics/monthly")
  MonthlyStatisticsResponse monthly(
      @RequestParam @DateTimeFormat(pattern = "yyyy-MM") YearMonth month) {
    return service.monthly(month);
  }
}
