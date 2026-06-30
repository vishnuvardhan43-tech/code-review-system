package com.vishnu.code_review_assistant.dto.dashboard;

import java.time.LocalDateTime;
import java.util.List;

public record DashboardOverviewDTO(
        long totalReviews,
        long activeRepositories,
        long completedReviews,
        long failedReviews,
        long pendingReviews,
        long inProgressReviews,
        long totalWebhooksReceived,
        long totalTokensUsed,
        double averageLatencySeconds,
        double aiReliabilityScore,
        double successRate,
        int retryRate,
        List<RecentReviewDTO> recentReviews,
        LocalDateTime generatedAt
) {
    public record RecentReviewDTO(
            String id,
            String repository,
            int prNumber,
            String status,
            String prTitle,
            LocalDateTime createdAt,
            LocalDateTime completedAt,
            Long durationSeconds,
            String modelUsed
    ) {}
}
