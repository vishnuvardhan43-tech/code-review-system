package com.vishnu.code_review_assistant.repository;

import com.vishnu.code_review_assistant.entity.CodeReviewTask;
import com.vishnu.code_review_assistant.entity.ReviewStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * Repository for CodeReviewTask entity.
 * Provides database access layer with optimized queries.
 */
@Repository
public interface CodeReviewTaskRepository extends JpaRepository<CodeReviewTask, String> {
    
    /**
     * Find task by GitHub webhook event ID.
     * Prevents duplicate processing of retried webhooks.
     */
    Optional<CodeReviewTask> findByWebhookEventId(String webhookEventId);

    /**
     * Find all tasks with given status.
     * Used for batch processing (retries, status tracking).
     */
    List<CodeReviewTask> findByStatus(ReviewStatus status);

    /**
     * Find failed tasks for retry processing.
     * Status = FAILED and retryCount < maxRetries.
     */
    @Query("SELECT t FROM CodeReviewTask t WHERE t.status = :status AND t.retryCount < :maxRetries ORDER BY t.updatedAt ASC")
    List<CodeReviewTask> findFailedTasksEligibleForRetry(
            @Param("status") ReviewStatus status,
            @Param("maxRetries") Integer maxRetries
    );

    /**
     * Find tasks in progress (not yet completed).
     */
    @Query("SELECT t FROM CodeReviewTask t WHERE t.status NOT IN ('COMPLETED', 'FAILED')")
    List<CodeReviewTask> findInProgressTasks();

    /**
     * Paginated query for PR-specific tasks.
     * Used for analytics dashboard (future Phase 10).
     */
    @Query("SELECT t FROM CodeReviewTask t WHERE t.repository = :repository AND t.prNumber = :prNumber ORDER BY t.createdAt DESC")
    Page<CodeReviewTask> findByRepositoryAndPrNumber(
            @Param("repository") String repository,
            @Param("prNumber") Integer prNumber,
            Pageable pageable
    );

    /**
     * Find tasks completed between two dates.
     * Used for analytics and reporting.
     */
    @Query("SELECT t FROM CodeReviewTask t WHERE t.completedAt IS NOT NULL AND t.completedAt BETWEEN :startDate AND :endDate ORDER BY t.completedAt DESC")
    Page<CodeReviewTask> findCompletedTasksBetween(
            @Param("startDate") LocalDateTime startDate,
            @Param("endDate") LocalDateTime endDate,
            Pageable pageable
    );

    /**
     * Count tasks by status (for monitoring dashboard).
     */
    long countByStatus(ReviewStatus status);

    /**
     * Find oldest incomplete task (for batch processing).
     */
    @Query("SELECT t FROM CodeReviewTask t WHERE t.status NOT IN ('COMPLETED', 'FAILED') ORDER BY t.createdAt ASC LIMIT 1")
    Optional<CodeReviewTask> findOldestIncompleteTask();

    /**
     * Find latest task for a given PR (for SHA comparison in synchronize events).
     */
    Optional<CodeReviewTask> findTopByRepositoryAndPrNumberOrderByCreatedAtDesc(
            String repository, Integer prNumber);

    /**
     * Find all non-terminal tasks for a given PR (for SUPERSEDED marking).
     */
    @Query("SELECT t FROM CodeReviewTask t WHERE t.repository = :repository AND t.prNumber = :prNumber " +
           "AND t.status NOT IN ('COMPLETED', 'FAILED', 'SUPERSEDED', 'STALE')")
    List<CodeReviewTask> findActiveTasksByRepositoryAndPrNumber(
            @Param("repository") String repository,
            @Param("prNumber") Integer prNumber);

    /**
     * Check if a task already exists with the given head SHA for this PR.
     * Used for synchronize deduplication.
     */
    Optional<CodeReviewTask> findByRepositoryAndPrNumberAndHeadSha(
            String repository, Integer prNumber, String headSha);

    /**
     * Find all tasks for a repository (dashboard).
     */
    Page<CodeReviewTask> findByRepository(String repository, Pageable pageable);

    /**
     * Count distinct repositories (dashboard).
     */
    @Query("SELECT COUNT(DISTINCT t.repository) FROM CodeReviewTask t")
    long countDistinctRepositories();

    /**
     * Find tasks by status with pagination (dashboard).
     */
    Page<CodeReviewTask> findByStatus(ReviewStatus status, Pageable pageable);
}
