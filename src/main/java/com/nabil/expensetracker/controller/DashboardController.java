package com.nabil.expensetracker.controller;

import com.nabil.expensetracker.dto.DashboardSummary;
import com.nabil.expensetracker.dto.MonthlyTrendItem;
import com.nabil.expensetracker.service.DashboardService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/dashboard")
public class DashboardController {

    private final DashboardService dashboardService;

    public DashboardController(DashboardService dashboardService) {
        this.dashboardService = dashboardService;
    }

    @GetMapping("/summary")
    public ResponseEntity<DashboardSummary> getSummary(
            @RequestParam(required = false) Integer month,
            @RequestParam(required = false) Integer year) {
        return ResponseEntity.ok(dashboardService.getSummary(month, year));
    }

    @GetMapping("/trend")
    public ResponseEntity<List<MonthlyTrendItem>> getTrend(
            @RequestParam(defaultValue = "6") int limit) {
        return ResponseEntity.ok(dashboardService.getMonthlyTrend(limit));
    }
}
