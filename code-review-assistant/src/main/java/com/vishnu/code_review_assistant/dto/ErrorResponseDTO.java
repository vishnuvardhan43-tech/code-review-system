package com.vishnu.code_review_assistant.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * Error response DTO.
 * Used by GlobalExceptionHandler for consistent error responses.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ErrorResponseDTO {
    
    /**
     * HTTP status code.
     */
    @JsonProperty("status")
    private Integer status;

    /**
     * Error code (application-specific).
     */
    @JsonProperty("errorCode")
    private String errorCode;

    /**
     * Human-readable error message.
     */
    @JsonProperty("message")
    private String message;

    /**
     * Detailed error description.
     */
    @JsonProperty("details")
    private String details;

    /**
     * Timestamp of error occurrence.
     */
    @JsonProperty("timestamp")
    private LocalDateTime timestamp;

    /**
     * Correlation ID for tracing (links to logs).
     */
    @JsonProperty("correlationId")
    private String correlationId;

    /**
     * Request path that caused error.
     */
    @JsonProperty("path")
    private String path;
}
