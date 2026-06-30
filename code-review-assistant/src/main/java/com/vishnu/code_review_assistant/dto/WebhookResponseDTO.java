package com.vishnu.code_review_assistant.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * Webhook acceptance response DTO.
 * Returned as 202 Accepted to GitHub webhook.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class WebhookResponseDTO {
    
    /**
     * Response status.
     */
    @JsonProperty("status")
    private String status;

    /**
     * Task ID for tracking analysis progress.
     */
    @JsonProperty("taskId")
    private String taskId;

    /**
     * Human-readable message.
     */
    @JsonProperty("message")
    private String message;

    /**
     * Estimated analysis duration (seconds).
     */
    @JsonProperty("estimatedDuration")
    private Integer estimatedDurationSeconds;

    /**
     * Timestamp of response.
     */
    @JsonProperty("timestamp")
    private LocalDateTime timestamp;

    /**
     * Correlation ID for tracing (links to logs).
     */
    @JsonProperty("correlationId")
    private String correlationId;
}
