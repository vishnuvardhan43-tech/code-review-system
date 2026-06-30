package com.vishnu.code_review_assistant.dto;

import com.vishnu.code_review_assistant.entity.ReviewStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * Code review task DTO for API responses.
 * Exposes subset of CodeReviewTask for external consumption.
 * Sensitive fields (full diffs, error traces) not exposed.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CodeReviewTaskDTO {
    
    /**
     * Task ID (UUID).
     */
    private String id;

    /**
     * GitHub PR number.
     */
    private Integer prNumber;

    /**
     * Repository (owner/repo).
     */
    private String repository;

    /**
     * Current lifecycle status.
     */
    private ReviewStatus status;

    /**
     * Current analysis progress message.
     */
    private String progressMessage;

    /**
     * When task was received.
     */
    private LocalDateTime createdAt;

    /**
     * When task was last updated.
     */
    private LocalDateTime updatedAt;

    /**
     * When task completed (null if not finished).
     */
    private LocalDateTime completedAt;

    /**
     * Estimated remaining time (milliseconds).
     * Null if not processing.
     */
    private Long estimatedRemainingMs;

    /**
     * Number of retry attempts.
     */
    private Integer retryCount;

    /**
     * Short error message if failed (full message not exposed).
     */
    private String errorSummary;
}
