package com.vishnu.code_review_assistant.controller;

import com.vishnu.code_review_assistant.dto.dashboard.*;
import com.vishnu.code_review_assistant.service.DashboardService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;

@Slf4j
@RestController
@RequestMapping("/dashboard")
public class DashboardController {

    private final DashboardService dashboardService;

    public DashboardController(DashboardService dashboardService) {
        this.dashboardService = dashboardService;
    }

    @GetMapping("/overview")
    public ResponseEntity<DashboardOverviewDTO> getOverview() {
        return ResponseEntity.ok(dashboardService.getOverview());
    }

    @GetMapping("/reviews")
    public ResponseEntity<Page<ReviewSummaryDTO>> getReviews(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String repository,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime to,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "createdAt") String sort,
            @RequestParam(defaultValue = "desc") String direction) {
        Sort.Direction dir = "asc".equalsIgnoreCase(direction) ? Sort.Direction.ASC : Sort.Direction.DESC;
        Pageable pageable = PageRequest.of(page, size, Sort.by(dir, sort));
        return ResponseEntity.ok(dashboardService.getReviews(status, repository, from, to, pageable));
    }

    @GetMapping("/reviews/{id}")
    public ResponseEntity<ReviewDetailDTO> getReviewDetail(@PathVariable String id) {
        return dashboardService.getReviewDetail(id)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/analytics/trends")
    public ResponseEntity<AnalyticsTrendDTO> getTrends(
            @RequestParam(defaultValue = "day") String interval,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime to) {
        return ResponseEntity.ok(dashboardService.getTrends(interval, from, to));
    }

    @GetMapping("/analytics/confidence")
    public ResponseEntity<AnalyticsConfidenceDTO> getConfidenceAnalytics() {
        return ResponseEntity.ok(dashboardService.getConfidenceAnalytics());
    }

    @GetMapping("/monitoring/pipeline")
    public ResponseEntity<MonitoringPipelineDTO> getPipelineMonitoring() {
        return ResponseEntity.ok(dashboardService.getPipelineMonitoring());
    }

    @GetMapping("/monitoring/webhooks")
    public ResponseEntity<MonitoringWebhookDTO> getWebhookMonitoring() {
        return ResponseEntity.ok(dashboardService.getWebhookMonitoring());
    }

    @GetMapping("/repositories")
    public ResponseEntity<RepositoryInsightsDTO> getRepositoryInsights() {
        return ResponseEntity.ok(dashboardService.getRepositoryInsights());
    }

    @GetMapping("/system/health")
    public ResponseEntity<SystemHealthDTO> getSystemHealth() {
        return ResponseEntity.ok(dashboardService.getSystemHealth());
    }
}
