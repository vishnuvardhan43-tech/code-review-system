package com.vishnu.code_review_assistant.repository;

import com.vishnu.code_review_assistant.entity.ReviewHistory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Repository for ReviewHistory entity.
 * Provides analytics and audit trail queries.
 */
@Repository
public interface ReviewHistoryRepository extends JpaRepository<ReviewHistory, String> {
    
    /**
     * Find all analysis records for a specific task.
     * Shows retry history and progression.
     */
    List<ReviewHistory> findByCodeReviewTaskIdOrderByCreatedAtAsc(String codeReviewTaskId);

    /**
     * Find analysis records by model used.
     * Used for model performance comparison.
     */
    @Query("SELECT h FROM ReviewHistory h WHERE h.modelUsed = :model ORDER BY h.createdAt DESC")
    Page<ReviewHistory> findByModelUsed(@Param("model") String model, Pageable pageable);

    /**
     * Aggregate statistics for analysis performance (Phase 10+).
     * Raw query for complex aggregations.
     */
    @Query(value = "SELECT AVG(analysis_time_ms) as avg_time, MIN(analysis_time_ms) as min_time, MAX(analysis_time_ms) as max_time, COUNT(*) as total FROM review_history WHERE created_at BETWEEN :startDate AND :endDate", nativeQuery = true)
    Object getAnalysisStatistics(
            @Param("startDate") LocalDateTime startDate,
            @Param("endDate") LocalDateTime endDate
    );

    /**
     * Find recently analyzed tasks for monitoring.
     */
    @Query("SELECT h FROM ReviewHistory h WHERE h.createdAt BETWEEN :start AND :end ORDER BY h.createdAt DESC")
    Page<ReviewHistory> findRecent(
            @Param("start") LocalDateTime start,
            @Param("end") LocalDateTime end,
            Pageable pageable
    );

    /**
     * Sum all tokens used (dashboard).
     */
    @Query("SELECT COALESCE(SUM(h.tokensUsed), 0) FROM ReviewHistory h WHERE h.tokensUsed IS NOT NULL")
    Long sumTokensUsed();
}
