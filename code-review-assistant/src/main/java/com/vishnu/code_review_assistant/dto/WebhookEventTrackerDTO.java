package com.vishnu.code_review_assistant.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.vishnu.code_review_assistant.entity.WebhookEventStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class WebhookEventTrackerDTO {

    @JsonProperty("deliveryId")
    private String deliveryId;

    @JsonProperty("eventType")
    private String eventType;

    @JsonProperty("action")
    private String action;

    @JsonProperty("repository")
    private String repository;

    @JsonProperty("prNumber")
    private Integer prNumber;

    @JsonProperty("status")
    private WebhookEventStatus status;

    @JsonProperty("taskId")
    private String taskId;

    @JsonProperty("receivedAt")
    private LocalDateTime receivedAt;

    @JsonProperty("processedAt")
    private LocalDateTime processedAt;
}
