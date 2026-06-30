package com.vishnu.code_review_assistant.integration.controller;

import com.vishnu.code_review_assistant.dto.dashboard.DashboardOverviewDTO;
import com.vishnu.code_review_assistant.dto.dashboard.MonitoringPipelineDTO;
import com.vishnu.code_review_assistant.dto.dashboard.RepositoryInsightsDTO;
import com.vishnu.code_review_assistant.entity.CodeReviewTask;
import com.vishnu.code_review_assistant.entity.ReviewHistory;
import com.vishnu.code_review_assistant.entity.ReviewStatus;
import com.vishnu.code_review_assistant.repository.CodeReviewTaskRepository;
import com.vishnu.code_review_assistant.repository.ReviewHistoryRepository;
import com.vishnu.code_review_assistant.repository.WebhookEventTrackerRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.web.reactive.function.client.WebClient;

import java.time.LocalDateTime;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = {
        "spring.datasource.url=jdbc:h2:mem:testdb",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "integration.ollama.base-url=http://localhost:9999",
        "integration.qdrant.base-url=http://localhost:9999",
        "integration.github.api-base-url=http://localhost:9999",
        "async.core-pool-size=2"
    })
class DashboardControllerIntegrationTest {

    @LocalServerPort
    private int port;

    @Autowired
    private CodeReviewTaskRepository taskRepository;

    @Autowired
    private ReviewHistoryRepository reviewHistoryRepository;

    @Autowired
    private WebhookEventTrackerRepository webhookTrackerRepository;

    private WebClient webClient;

    @BeforeEach
    void setUp() {
        webClient = WebClient.create("http://localhost:" + port + "/api");

        taskRepository.deleteAll();
        reviewHistoryRepository.deleteAll();
        webhookTrackerRepository.deleteAll();

        CodeReviewTask task = taskRepository.save(CodeReviewTask.builder()
                .webhookEventId("wh-it-1")
                .prNumber(42)
                .repository("org/test-repo")
                .status(ReviewStatus.COMPLETED)
                .retryCount(0)
                .createdAt(LocalDateTime.now().minusHours(1))
                .completedAt(LocalDateTime.now())
                .build());

        reviewHistoryRepository.save(ReviewHistory.builder()
                .id(UUID.randomUUID().toString())
                .codeReviewTaskId(task.getId())
                .modelUsed("deepseek-coder:6.7b")
                .tokensUsed(1500)
                .analysisTimeMs(45000)
                .similarPatternsFound(3)
                .createdAt(LocalDateTime.now())
                .build());
    }

    @Test
    void shouldReturnOverview() {
        DashboardOverviewDTO overview = webClient.get()
                .uri("/dashboard/overview")
                .retrieve()
                .bodyToMono(DashboardOverviewDTO.class)
                .block();

        assertNotNull(overview);
        assertTrue(overview.totalReviews() >= 1);
        assertTrue(overview.completedReviews() >= 1);
        assertTrue(overview.activeRepositories() >= 1);
        assertTrue(overview.totalTokensUsed() >= 1500);
        assertTrue(overview.aiReliabilityScore() > 0);
        assertTrue(overview.successRate() > 0);
    }

    @Test
    void shouldReturnPipelineMonitoring() {
        MonitoringPipelineDTO monitoring = webClient.get()
                .uri("/dashboard/monitoring/pipeline")
                .retrieve()
                .bodyToMono(MonitoringPipelineDTO.class)
                .block();

        assertNotNull(monitoring);
        assertTrue(monitoring.totalTasks() >= 1);
        assertTrue(monitoring.completedTasks() >= 1);
        assertNotNull(monitoring.health());
        assertNotNull(monitoring.statusDistribution());
    }

    @Test
    void shouldReturnRepositoryInsights() {
        RepositoryInsightsDTO insights = webClient.get()
                .uri("/dashboard/repositories")
                .retrieve()
                .bodyToMono(RepositoryInsightsDTO.class)
                .block();

        assertNotNull(insights);
        assertTrue(insights.totalRepositories() >= 1);
        assertFalse(insights.mostActive().isEmpty());
    }

    @Test
    void shouldReturnSystemHealth() {
        var health = webClient.get()
                .uri("/dashboard/system/health")
                .retrieve()
                .bodyToMono(com.vishnu.code_review_assistant.dto.dashboard.SystemHealthDTO.class)
                .block();

        assertNotNull(health);
        assertNotNull(health.backend());
        assertNotNull(health.asyncExecutor());
        assertNotNull(health.gitHubRateLimit());
    }

    @Test
    void shouldReturnAnalyticsTrends() {
        var trends = webClient.get()
                .uri(uriBuilder -> uriBuilder.path("/dashboard/analytics/trends")
                        .queryParam("interval", "day")
                        .build())
                .retrieve()
                .bodyToMono(com.vishnu.code_review_assistant.dto.dashboard.AnalyticsTrendDTO.class)
                .block();

        assertNotNull(trends);
        assertNotNull(trends.reviewVolume());
        assertNotNull(trends.interval());
    }
}
