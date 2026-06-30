package com.vishnu.code_review_assistant.repository;

import com.vishnu.code_review_assistant.entity.WebhookEventStatus;
import com.vishnu.code_review_assistant.entity.WebhookEventTracker;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface WebhookEventTrackerRepository extends JpaRepository<WebhookEventTracker, String> {

    Optional<WebhookEventTracker> findByDeliveryId(String deliveryId);

    List<WebhookEventTracker> findByStatus(WebhookEventStatus status);

    List<WebhookEventTracker> findByStatusAndReceivedAtBefore(WebhookEventStatus status, LocalDateTime before);

    long countByStatus(WebhookEventStatus status);

    Page<WebhookEventTracker> findByRepositoryOrderByReceivedAtDesc(String repository, Pageable pageable);
}
