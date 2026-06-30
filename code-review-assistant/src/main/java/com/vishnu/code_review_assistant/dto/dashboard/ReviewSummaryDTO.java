package com.vishnu.code_review_assistant.dto.dashboard;

import java.time.LocalDateTime;

public record ReviewSummaryDTO(
        String id,
        String repository,
        int prNumber,
        String prTitle,
        String branch,
        String status,
        String errorMessage,
        int retryCount,
        int analysisTimeMs,
        int tokensUsed,
        String modelUsed,
        int similarPatternsFound,
        LocalDateTime createdAt,
        LocalDateTime completedAt,
        Long durationSeconds
) {}
