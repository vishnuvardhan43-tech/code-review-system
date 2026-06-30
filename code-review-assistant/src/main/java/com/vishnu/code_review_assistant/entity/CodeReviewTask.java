package com.vishnu.code_review_assistant.entity;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;
import org.springframework.data.domain.Persistable;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Code review task entity.
 * Represents a single GitHub PR webhook triggered code review request.
 * 
 * Lifecycle: RECEIVED → PROCESSING → AI_ANALYZING → GENERATING_REVIEW → POSTING_TO_GITHUB → COMPLETED/FAILED
 * 
 * Retryable on failure (limited to maxRetries before FAILED status).
 * 
 * Implements Persistable to ensure Spring Data JPA always calls persist()
 * for newly created entities with manually-assigned IDs, avoiding Hibernate 6
 * merge() issues that can cause "pk is null" NullPointerException.
 */
@Entity
@Table(name = "code_review_task", indexes = {
    @Index(name = "idx_status", columnList = "status"),
    @Index(name = "idx_webhook_event_id", columnList = "webhook_event_id", unique = true),
    @Index(name = "idx_created_at", columnList = "created_at"),
    @Index(name = "idx_pr_number_repo", columnList = "pr_number, repository"),
    @Index(name = "idx_pr_head_sha", columnList = "pr_number, repository, head_sha", unique = true)
})
@Getter
@Setter
@ToString
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
@NoArgsConstructor
@AllArgsConstructor
@Builder(toBuilder = true)
public class CodeReviewTask implements Persistable<String> {
    
    /**
     * Primary key: UUID ensures global uniqueness across distributed deployments.
     */
    @Id
    @Column(name = "id", columnDefinition = "CHAR(36)")
    @EqualsAndHashCode.Include
    private String id;

    /**
     * Controls persist vs merge decision in Spring Data JPA save().
     * true = persist (for new entities), false = merge (for existing/loaded entities).
     * Set by @PostLoad (existing entities) and @PostPersist (after first save).
     */
    @Transient
    @Builder.Default
    @Getter(AccessLevel.NONE)
    @Setter(AccessLevel.NONE)
    private boolean isNew = true;

    @Override
    public boolean isNew() {
        return isNew;
    }

    @PostPersist
    @PostLoad
    private void markNotNew() {
        this.isNew = false;
    }

    /**
     * GitHub webhook event ID (unique per webhook delivery).
     * Prevents duplicate processing of retried webhooks.
     */
    @Column(name = "webhook_event_id", nullable = false, unique = true, length = 50)
    private String webhookEventId;

    /**
     * GitHub PR number.
     */
    @Column(name = "pr_number", nullable = false)
    private Integer prNumber;

    /**
     * GitHub repository (format: "owner/repo").
     */
    @Column(name = "repository", nullable = false, length = 255)
    private String repository;

    /**
     * Branch name being reviewed.
     */
    @Column(name = "branch", length = 255)
    private String branch;

    /**
     * PR head commit SHA (commit being reviewed).
     * Used for delta detection and PR Review API commit_id field.
     */
    @Column(name = "head_sha", length = 64)
    private String headSha;

    /**
     * PR base commit SHA (target branch tip).
     * Used for delta detection between synchronize events.
     */
    @Column(name = "base_sha", length = 64)
    private String baseSha;

    /**
     * Base branch name (e.g. "main", "master").
     */
    @Column(name = "base_ref", length = 255)
    private String baseRef;

    /**
     * PR title at time of review.
     * Stored for context in review generation.
     */
    @Column(name = "pr_title", length = 512)
    private String prTitle;

    /**
     * Current lifecycle status.
     */
    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 50)
    private ReviewStatus status;

    /**
     * Code diff extracted from GitHub PR.
     * Stored for auditing and future analytics.
     */
    @Column(name = "code_diff", columnDefinition = "LONGTEXT")
    private String codeDiff;

    /**
     * AI-generated review content (JSON or markdown).
     * Nullable while analysis is in progress.
     */
    @Column(name = "ai_review_content", columnDefinition = "LONGTEXT")
    private String aiReviewContent;

    /**
     * Error message if status is FAILED.
     * Stores last failure reason for debugging.
     */
    @Column(name = "error_message", columnDefinition = "TEXT")
    private String errorMessage;

    /**
     * Number of times this task has been retried.
     */
    @Column(name = "retry_count")
    @Builder.Default
    private Integer retryCount = 0;

    /**
     * GitHub review comment ID returned by GitHub API.
     * Links back to the posted review for future updates.
     */
    @Column(name = "github_review_id")
    private Long githubReviewId;

    /**
     * When the task was received (webhook arrival).
     */
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    /**
     * When the task was last updated.
     * Tracks progress through state machine.
     */
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    /**
     * When the task completed (COMPLETED or FAILED).
     */
    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    /**
     * Model used for AI analysis (e.g. "deepseek-coder:6.7b").
     */
    @Column(name = "model_used", length = 100)
    private String modelUsed;

    /**
     * Number of tokens generated by the model.
     */
    @Column(name = "tokens_used")
    private Integer tokensUsed;

    /**
     * Analysis duration in milliseconds (client-side wall clock).
     */
    @Column(name = "analysis_time_ms")
    private Long analysisTimeMs;

    /**
     * Pre-persist: Initialize timestamps and ID.
     */
    @PrePersist
    protected void onCreate() {
        if (id == null) {
            id = UUID.randomUUID().toString();
        }
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
        if (updatedAt == null) {
            updatedAt = LocalDateTime.now();
        }
        if (retryCount == null) {
            retryCount = 0;
        }
    }

    /**
     * Pre-update: Update timestamp.
     */
    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}
