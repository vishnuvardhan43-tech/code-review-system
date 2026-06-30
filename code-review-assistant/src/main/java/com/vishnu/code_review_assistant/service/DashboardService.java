package com.vishnu.code_review_assistant.service;

import com.vishnu.code_review_assistant.dto.dashboard.*;
import com.vishnu.code_review_assistant.entity.CodeReviewTask;
import com.vishnu.code_review_assistant.entity.ReviewHistory;
import com.vishnu.code_review_assistant.entity.ReviewStatus;
import com.vishnu.code_review_assistant.entity.WebhookEventStatus;
import com.vishnu.code_review_assistant.entity.WebhookEventTracker;
import com.vishnu.code_review_assistant.github.GitHubRateLimitManager;
import com.vishnu.code_review_assistant.repository.CodeReviewTaskRepository;
import com.vishnu.code_review_assistant.repository.ReviewHistoryRepository;
import com.vishnu.code_review_assistant.repository.WebhookEventTrackerRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
public class DashboardService {

    private final CodeReviewTaskRepository taskRepository;
    private final ReviewHistoryRepository reviewHistoryRepository;
    private final WebhookEventTrackerRepository webhookTrackerRepository;
    private final GitHubRateLimitManager rateLimitManager;
    private final ThreadPoolTaskExecutor asyncExecutor;

    public DashboardService(CodeReviewTaskRepository taskRepository,
                             ReviewHistoryRepository reviewHistoryRepository,
                             WebhookEventTrackerRepository webhookTrackerRepository,
                             GitHubRateLimitManager rateLimitManager,
                             ThreadPoolTaskExecutor asyncExecutor) {
        this.taskRepository = taskRepository;
        this.reviewHistoryRepository = reviewHistoryRepository;
        this.webhookTrackerRepository = webhookTrackerRepository;
        this.rateLimitManager = rateLimitManager;
        this.asyncExecutor = asyncExecutor;
    }

    @Transactional(readOnly = true)
    public DashboardOverviewDTO getOverview() {
        long total = taskRepository.count();
        long completed = taskRepository.countByStatus(ReviewStatus.COMPLETED);
        long failed = taskRepository.countByStatus(ReviewStatus.FAILED);
        long inProgress = taskRepository.countByStatus(ReviewStatus.PROCESSING)
                + taskRepository.countByStatus(ReviewStatus.AI_ANALYZING)
                + taskRepository.countByStatus(ReviewStatus.GENERATING_REVIEW)
                + taskRepository.countByStatus(ReviewStatus.POSTING_TO_GITHUB);
        long pending = taskRepository.countByStatus(ReviewStatus.RECEIVED);
        long webhooks = webhookTrackerRepository.count();
        long tokens = Optional.ofNullable(reviewHistoryRepository.sumTokensUsed()).orElse(0L);
        double avgLatency = computeAverageLatency();
        double successRate = total > 0 ? (double) completed / total * 100 : 100.0;
        int retryRate = computeRetryRate(total);

        double reliability = computeReliabilityScore(completed, failed, avgLatency);
        long repos = taskRepository.countDistinctRepositories();
        List<DashboardOverviewDTO.RecentReviewDTO> recent = loadRecentReviews();

        return new DashboardOverviewDTO(
                total, repos, completed, failed, pending, inProgress,
                webhooks, tokens, avgLatency, reliability, successRate, retryRate,
                recent, LocalDateTime.now());
    }

    @Transactional(readOnly = true)
    public Page<ReviewSummaryDTO> getReviews(String status, String repository,
                                              LocalDateTime from, LocalDateTime to,
                                              Pageable pageable) {
        Page<CodeReviewTask> tasks;
        if (status != null && !status.isBlank()) {
            tasks = taskRepository.findByStatus(ReviewStatus.valueOf(status.toUpperCase()), pageable);
        } else if (from != null && to != null) {
            tasks = taskRepository.findCompletedTasksBetween(from, to, pageable);
        } else if (repository != null && !repository.isBlank()) {
            Pageable allPageable = PageRequest.of(0, Integer.MAX_VALUE, pageable.getSort());
            tasks = taskRepository.findByRepository(repository, allPageable);
        } else {
            tasks = taskRepository.findAll(pageable);
        }

        return tasks.map(this::toReviewSummary);
    }

    @Transactional(readOnly = true)
    public Optional<ReviewDetailDTO> getReviewDetail(String id) {
        return taskRepository.findById(id).map(task -> {
            ReviewHistory history = reviewHistoryRepository
                    .findByCodeReviewTaskIdOrderByCreatedAtAsc(id)
                    .stream().findFirst().orElse(null);

            ReviewDetailDTO.ReviewHistoryInfo analysis = null;
            if (history != null) {
                analysis = new ReviewDetailDTO.ReviewHistoryInfo(
                        history.getModelUsed(),
                        history.getTokensUsed() != null ? history.getTokensUsed() : 0,
                        history.getAnalysisTimeMs() != null ? history.getAnalysisTimeMs() : 0,
                        history.getSimilarPatternsFound() != null ? history.getSimilarPatternsFound() : 0,
                        history.getCreatedAt());
            }

            Long duration = null;
            if (task.getCreatedAt() != null && task.getCompletedAt() != null) {
                duration = Duration.between(task.getCreatedAt(), task.getCompletedAt()).toSeconds();
            }

            return new ReviewDetailDTO(
                    task.getId(), task.getRepository(), task.getPrNumber(),
                    task.getPrTitle(), task.getBranch(), task.getHeadSha(),
                    task.getBaseSha(), task.getBaseRef(), task.getStatus().name(),
                    task.getRetryCount(), task.getErrorMessage(),
                    task.getCodeDiff(), task.getAiReviewContent(),
                    task.getGithubReviewId(), task.getCreatedAt(),
                    task.getCompletedAt(), duration, analysis);
        });
    }

    @Transactional(readOnly = true)
    public AnalyticsTrendDTO getTrends(String interval, LocalDateTime from, LocalDateTime to) {
        if (from == null) from = LocalDateTime.now().minusDays(7);
        if (to == null) to = LocalDateTime.now();

        Page<CodeReviewTask> completedTasks = taskRepository
                .findCompletedTasksBetween(from, to, PageRequest.of(0, 1000));

        Map<String, Long> volume = new TreeMap<>();
        Map<String, Long> latency = new TreeMap<>();
        Map<String, Long> tokens = new TreeMap<>();
        Map<String, Long> success = new TreeMap<>();

        for (CodeReviewTask task : completedTasks.getContent()) {
            String key = formatPeriod(task.getCreatedAt(), interval);
            volume.merge(key, 1L, Long::sum);

            if (task.getCreatedAt() != null && task.getCompletedAt() != null) {
                long secs = Duration.between(task.getCreatedAt(), task.getCompletedAt()).toSeconds();
                latency.merge(key, secs, Long::sum);
            }

            if (task.getStatus() == ReviewStatus.COMPLETED) {
                success.merge(key, 1L, Long::sum);
            }
        }

        List<ReviewHistory> histories = reviewHistoryRepository
                .findRecent(from, to, PageRequest.of(0, 1000)).getContent();
        for (ReviewHistory h : histories) {
            String key = formatPeriod(h.getCreatedAt(), interval);
            if (h.getTokensUsed() != null) {
                tokens.merge(key, (long) h.getTokensUsed(), Long::sum);
            }
        }

        return new AnalyticsTrendDTO(
                toTimeSeries(volume), toTimeSeries(latency),
                toTimeSeries(tokens), toTimeSeries(success), interval);
    }

    @Transactional(readOnly = true)
    public AnalyticsConfidenceDTO getConfidenceAnalytics() {
        List<CodeReviewTask> all = taskRepository.findAll();
        long completed = all.stream().filter(t -> t.getStatus() == ReviewStatus.COMPLETED).count();

        List<Map<String, Object>> severityDist = List.of(
            Map.of("name", "critical", "value", 0),
            Map.of("name", "major", "value", 0),
            Map.of("name", "minor", "value", 0),
            Map.of("name", "info", "value", 0)
        );

        return new AnalyticsConfidenceDTO(
                0.0, 0.0, 0, 0, 0, 0.0,
                List.of(), severityDist, List.of(), List.of(),
                "Confidence analytics require Phase 3D metric persistence. "
                + "Structured stub ready for population.");
    }

    @Transactional(readOnly = true)
    public MonitoringPipelineDTO getPipelineMonitoring() {
        long total = taskRepository.count();
        long completed = taskRepository.countByStatus(ReviewStatus.COMPLETED);
        long failed = taskRepository.countByStatus(ReviewStatus.FAILED);
        long inProgress = taskRepository.countByStatus(ReviewStatus.PROCESSING)
                + taskRepository.countByStatus(ReviewStatus.AI_ANALYZING)
                + taskRepository.countByStatus(ReviewStatus.GENERATING_REVIEW)
                + taskRepository.countByStatus(ReviewStatus.POSTING_TO_GITHUB);
        long pending = taskRepository.countByStatus(ReviewStatus.RECEIVED);
        long stale = taskRepository.countByStatus(ReviewStatus.STALE);
        long retried = taskRepository.countByStatus(ReviewStatus.RETRYING);

        double avgRetry = total > 0 ? taskRepository.findAll().stream()
                .mapToInt(t -> t.getRetryCount() != null ? t.getRetryCount() : 0)
                .average().orElse(0) : 0;

        Map<String, Long> statusDist = Arrays.stream(ReviewStatus.values())
                .collect(Collectors.toMap(Enum::name, s -> taskRepository.countByStatus(s)));

        double completionRate = total > 0 ? (double) completed / total * 100 : 100;
        double failureRate = total > 0 ? (double) failed / total * 100 : 0;
        double retryRate = total > 0 ? (double) retried / total * 100 : 0;
        long totalRetries = taskRepository.findAll().stream()
                .mapToInt(t -> t.getRetryCount() != null ? t.getRetryCount() : 0).sum();

        return new MonitoringPipelineDTO(
                total, completed, failed, inProgress, pending, stale, retried,
                Math.round(avgRetry * 100.0) / 100.0, statusDist,
                new MonitoringPipelineDTO.PipelineHealth(
                        computePipelineHealth(completionRate, failureRate),
                        Math.round(completionRate * 100.0) / 100.0,
                        Math.round(failureRate * 100.0) / 100.0,
                        Math.round(retryRate * 100.0) / 100.0, totalRetries));
    }

    @Transactional(readOnly = true)
    public MonitoringWebhookDTO getWebhookMonitoring() {
        long total = webhookTrackerRepository.count();
        long completed = webhookTrackerRepository.countByStatus(WebhookEventStatus.COMPLETED);
        long failed = webhookTrackerRepository.countByStatus(WebhookEventStatus.FAILED);
        long ignored = webhookTrackerRepository.countByStatus(WebhookEventStatus.IGNORED);
        long processing = webhookTrackerRepository.countByStatus(WebhookEventStatus.PROCESSING);

        List<CodeReviewTask> recentTasks = taskRepository
                .findCompletedTasksBetween(LocalDateTime.now().minusDays(1), LocalDateTime.now(),
                        PageRequest.of(0, 1)).getContent();
        long lastEventMinutesAgo = recentTasks.isEmpty() ? -1 :
                Duration.between(recentTasks.get(0).getCreatedAt(), LocalDateTime.now()).toMinutes();

        double successRate = total > 0 ? (double) completed / total * 100 : 100;

        return new MonitoringWebhookDTO(
                total, completed, failed, ignored, processing,
                List.of(), List.of(),
                new MonitoringWebhookDTO.WebhookHealth(
                        successRate >= 90 ? "HEALTHY" : successRate >= 70 ? "DEGRADED" : "UNHEALTHY",
                        Math.round(successRate * 100.0) / 100.0, lastEventMinutesAgo));
    }

    @Transactional(readOnly = true)
    public RepositoryInsightsDTO getRepositoryInsights() {
        List<CodeReviewTask> all = taskRepository.findAll();

        Map<String, List<CodeReviewTask>> byRepo = all.stream()
                .collect(Collectors.groupingBy(CodeReviewTask::getRepository));
        long totalRepos = byRepo.size();

        List<RepositoryInsightsDTO.RepoActivity> mostActive = byRepo.entrySet().stream()
                .map(e -> {
                    long reviews = e.getValue().size();
                    long success = e.getValue().stream()
                            .filter(t -> t.getStatus() == ReviewStatus.COMPLETED).count();
                    long failure = e.getValue().stream()
                            .filter(t -> t.getStatus() == ReviewStatus.FAILED).count();
                    String last = e.getValue().stream()
                            .max(Comparator.comparing(CodeReviewTask::getCreatedAt))
                            .map(t -> t.getCreatedAt().toString()).orElse("");
                    return new RepositoryInsightsDTO.RepoActivity(e.getKey(), reviews, success, failure, last);
                })
                .sorted((a, b) -> Long.compare(b.reviewCount(), a.reviewCount()))
                .limit(10)
                .toList();

        return new RepositoryInsightsDTO(totalRepos, mostActive, List.of(), List.of(), List.of(), List.of());
    }

    @Transactional(readOnly = true)
    public SystemHealthDTO getSystemHealth() {
        return new SystemHealthDTO(
                new SystemHealthDTO.ComponentHealth("Backend", "UP", System.currentTimeMillis(), "Spring Boot 3.5.14"),
                new SystemHealthDTO.ComponentHealth("Ollama", "UNKNOWN", System.currentTimeMillis(), "Health check not available"),
                new SystemHealthDTO.ComponentHealth("Qdrant", "UNKNOWN", System.currentTimeMillis(), "Health check not available"),
                new SystemHealthDTO.ComponentHealth("GitHub API", "UNKNOWN", System.currentTimeMillis(), "Health check not available"),
                new SystemHealthDTO.RateLimitHealth(
                        rateLimitManager.isHealthy() ? "HEALTHY" : "LOW",
                        rateLimitManager.getRemaining(), rateLimitManager.getLimit(),
                        rateLimitManager.getResetEpoch(), rateLimitManager.isHealthy()),
                new SystemHealthDTO.AsyncHealth(
                        "UP", asyncExecutor.getActiveCount(), asyncExecutor.getPoolSize(),
                        asyncExecutor.getQueueSize(), asyncExecutor.getCorePoolSize(),
                        asyncExecutor.getMaxPoolSize()));
    }

    private double computeAverageLatency() {
        Page<CodeReviewTask> completed = taskRepository
                .findCompletedTasksBetween(LocalDateTime.now().minusDays(30), LocalDateTime.now(),
                        PageRequest.of(0, 1000));
        var list = completed.getContent().stream()
                .filter(t -> t.getCreatedAt() != null && t.getCompletedAt() != null)
                .mapToLong(t -> Duration.between(t.getCreatedAt(), t.getCompletedAt()).toSeconds())
                .filter(s -> s > 0)
                .boxed().toList();
        if (list.isEmpty()) return 0;
        return Math.round(list.stream().mapToLong(Long::longValue).average().orElse(0) * 100.0) / 100.0;
    }

    private int computeRetryRate(long total) {
        if (total == 0) return 0;
        long retried = taskRepository.findAll().stream()
                .filter(t -> t.getRetryCount() != null && t.getRetryCount() > 0).count();
        return (int) Math.round((double) retried / total * 100);
    }

    private double computeReliabilityScore(long completed, long failed, double avgLatency) {
        long total = completed + failed;
        if (total == 0) return 100.0;
        double successWeight = 0.6;
        double latencyWeight = 0.4;
        double successScore = (double) completed / total * 100;
        double latencyScore = Math.max(0, 100 - (avgLatency / 60));
        return Math.round((successScore * successWeight + latencyScore * latencyWeight) * 100.0) / 100.0;
    }

    private String computePipelineHealth(double completionRate, double failureRate) {
        if (completionRate >= 90) return "HEALTHY";
        if (failureRate >= 30) return "UNHEALTHY";
        if (failureRate >= 10) return "DEGRADED";
        return "HEALTHY";
    }

    private List<DashboardOverviewDTO.RecentReviewDTO> loadRecentReviews() {
        return taskRepository.findCompletedTasksBetween(
                LocalDateTime.now().minusDays(7), LocalDateTime.now(),
                PageRequest.of(0, 10)).getContent().stream()
                .map(task -> {
                    Long duration = null;
                    if (task.getCreatedAt() != null && task.getCompletedAt() != null) {
                        duration = Duration.between(task.getCreatedAt(), task.getCompletedAt()).toSeconds();
                    }
                    String model = reviewHistoryRepository
                            .findByCodeReviewTaskIdOrderByCreatedAtAsc(task.getId())
                            .stream().findFirst().map(ReviewHistory::getModelUsed).orElse(null);
                    return new DashboardOverviewDTO.RecentReviewDTO(
                            task.getId(), task.getRepository(), task.getPrNumber(),
                            task.getStatus().name(), task.getPrTitle(),
                            task.getCreatedAt(), task.getCompletedAt(), duration, model);
                }).toList();
    }

    private ReviewSummaryDTO toReviewSummary(CodeReviewTask task) {
        ReviewHistory history = reviewHistoryRepository
                .findByCodeReviewTaskIdOrderByCreatedAtAsc(task.getId())
                .stream().findFirst().orElse(null);

        Long duration = null;
        if (task.getCreatedAt() != null && task.getCompletedAt() != null) {
            duration = Duration.between(task.getCreatedAt(), task.getCompletedAt()).toSeconds();
        }

        return new ReviewSummaryDTO(
                task.getId(), task.getRepository(), task.getPrNumber(),
                task.getPrTitle(), task.getBranch(), task.getStatus().name(),
                task.getErrorMessage(), task.getRetryCount(),
                history != null && history.getAnalysisTimeMs() != null ? history.getAnalysisTimeMs() : 0,
                history != null && history.getTokensUsed() != null ? history.getTokensUsed() : 0,
                history != null ? history.getModelUsed() : null,
                history != null && history.getSimilarPatternsFound() != null ? history.getSimilarPatternsFound() : 0,
                task.getCreatedAt(), task.getCompletedAt(), duration);
    }

    private String formatPeriod(LocalDateTime dt, String interval) {
        if (dt == null) return "unknown";
        return switch (interval != null ? interval : "day") {
            case "hour" -> String.format("%s-%02d:00", dt.toLocalDate(), dt.getHour());
            case "week" -> String.format("%s-W%02d", dt.getYear(), dt.getDayOfYear() / 7);
            case "month" -> String.format("%s-%02d", dt.getYear(), dt.getMonthValue());
            default -> dt.toLocalDate().toString();
        };
    }

    private List<AnalyticsTrendDTO.TimeSeriesPoint> toTimeSeries(Map<String, Long> data) {
        return data.entrySet().stream()
                .map(e -> AnalyticsTrendDTO.TimeSeriesPoint.of(e.getKey(), e.getValue()))
                .toList();
    }
}
