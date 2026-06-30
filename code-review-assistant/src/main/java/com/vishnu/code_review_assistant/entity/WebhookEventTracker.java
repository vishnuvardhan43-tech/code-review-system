package com.vishnu.code_review_assistant.entity;

import jakarta.persistence.*;
import lombok.*;
import org.springframework.data.domain.Persistable;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "webhook_event_tracker", indexes = {
    @Index(name = "idx_wet_delivery_id", columnList = "delivery_id", unique = true),
    @Index(name = "idx_wet_status", columnList = "status"),
    @Index(name = "idx_wet_received_at", columnList = "received_at"),
    @Index(name = "idx_wet_repo_pr", columnList = "repository, pr_number")
})
@Getter
@Setter
@ToString
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
@NoArgsConstructor
@AllArgsConstructor
@Builder(toBuilder = true)
public class WebhookEventTracker implements Persistable<String> {

    @Id
    @Column(name = "id", columnDefinition = "CHAR(36)")
    @EqualsAndHashCode.Include
    private String id;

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

    @Column(name = "delivery_id", nullable = false, unique = true, length = 50)
    private String deliveryId;

    @Column(name = "event_type", length = 50)
    private String eventType;

    @Column(name = "action", length = 50)
    private String action;

    @Column(name = "repository", length = 255)
    private String repository;

    @Column(name = "pr_number")
    private Integer prNumber;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    private WebhookEventStatus status;

    @Column(name = "task_id", length = 36)
    private String taskId;

    @Column(name = "retry_count")
    @Builder.Default
    private Integer retryCount = 0;

    @Column(name = "received_at", nullable = false, updatable = false)
    private LocalDateTime receivedAt;

    @Column(name = "processed_at")
    private LocalDateTime processedAt;

    @PrePersist
    protected void onCreate() {
        if (receivedAt == null) {
            receivedAt = LocalDateTime.now();
        }
        if (retryCount == null) {
            retryCount = 0;
        }
    }
}
