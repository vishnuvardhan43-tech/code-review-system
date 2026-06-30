package com.vishnu.code_review_assistant.dto.dashboard;

import java.time.LocalDateTime;

public record ReviewDetailDTO(
        String id,
        String repository,
        int prNumber,
        String prTitle,
        String branch,
        String headSha,
        String baseSha,
        String baseRef,
        String status,
        int retryCount,
        String errorMessage,
        String codeDiffPreview,
        String aiReviewContent,
        Long githubReviewId,
        LocalDateTime createdAt,
        LocalDateTime completedAt,
        Long durationSeconds,
        ReviewHistoryInfo latestAnalysis
) {
    public record ReviewHistoryInfo(
            String modelUsed,
            int tokensUsed,
            int analysisTimeMs,
            int similarPatternsFound,
            LocalDateTime analyzedAt
    ) {}
}
