package com.vishnu.code_review_assistant.entity;

import jakarta.persistence.*;
import lombok.*;
import org.springframework.data.domain.Persistable;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Review analysis audit trail.
 * One record per analysis attempt (can be multiple per task if retried).
 * 
 * Used for:
 * - Performance monitoring (analysis time, token usage)
 * - Cost tracking (for future cloud deployment)
 * - Model performance comparison (A/B testing)
 * - Debugging analysis failures
 * 
 * Implements Persistable to ensure Spring Data JPA always calls persist()
 * for newly created entities with manually-assigned IDs, avoiding Hibernate 6
 * merge() issues that can cause "pk is null" NullPointerException.
 */
@Entity
@Table(name = "review_history", indexes = {
    @Index(name = "idx_task_id", columnList = "code_review_task_id"),
    @Index(name = "idx_rh_created_at", columnList = "created_at"),
    @Index(name = "idx_model_used", columnList = "model_used")
})
@Getter
@Setter
@ToString
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
@NoArgsConstructor
@AllArgsConstructor
@Builder(toBuilder = true)
public class ReviewHistory implements Persistable<String> {
    
    /**
     * Primary key: UUID for each analysis record.
     */
    @Id
    @Column(name = "id", columnDefinition = "CHAR(36)")
    @EqualsAndHashCode.Include
    private String id;

    /**
     * Controls persist vs merge decision in Spring Data JPA save().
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
     * Foreign key to CodeReviewTask.
     */
    @Column(name = "code_review_task_id", nullable = false, length = 36)
    private String codeReviewTaskId;

    /**
     * Model name used for this analysis (e.g., "deepseek-coder:6.7b").
     * Enables model performance tracking and comparison.
     */
    @Column(name = "model_used", nullable = false, length = 100)
    private String modelUsed;

    /**
     * Total tokens consumed by Ollama for this analysis.
     * Used for cost estimation in cloud deployments.
     */
    @Column(name = "tokens_used")
    private Integer tokensUsed;

    /**
     * Time spent on LLM inference (milliseconds).
     * SLO metric: target < 60000ms for MVP.
     */
    @Column(name = "analysis_time_ms")
    private Integer analysisTimeMs;

    /**
     * Number of similar historical patterns retrieved from Qdrant.
     * Metrics for RAG effectiveness.
     */
    @Column(name = "similar_patterns_found")
    private Integer similarPatternsFound;

    /**
     * When this analysis attempt occurred.
     */
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
    }
}
