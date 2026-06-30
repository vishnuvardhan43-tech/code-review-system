package com.vishnu.code_review_assistant.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TriggerReviewResponse {
    @JsonProperty("taskId")
    private String taskId;

    @JsonProperty("status")
    private String status;

    @JsonProperty("message")
    private String message;

    @JsonProperty("repository")
    private String repository;

    @JsonProperty("prNumber")
    private Integer prNumber;
}
