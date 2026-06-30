package com.vishnu.code_review_assistant.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Ollama API response DTO.
 * Maps responses from Ollama /api/generate endpoint.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonIgnoreProperties(ignoreUnknown = true)
public class OllamaResponseDTO {
    
    /**
     * The generated text response.
     */
    @JsonProperty("response")
    private String response;

    /**
     * Model name used.
     */
    @JsonProperty("model")
    private String model;

    /**
     * Timestamp of completion.
     */
    @JsonProperty("created_at")
    private String createdAt;

    /**
     * Whether response is complete.
     */
    @JsonProperty("done")
    private Boolean done;

    /**
     * Total duration of inference (nanoseconds).
     */
    @JsonProperty("total_duration")
    private Long totalDuration;

    /**
     * Load duration (nanoseconds).
     */
    @JsonProperty("load_duration")
    private Long loadDuration;

    /**
     * Prompt evaluation duration (nanoseconds).
     */
    @JsonProperty("prompt_eval_duration")
    private Long promptEvalDuration;

    /**
     * Evaluation duration (nanoseconds).
     */
    @JsonProperty("eval_duration")
    private Long evalDuration;

    /**
     * Number of tokens in prompt.
     */
    @JsonProperty("prompt_eval_count")
    private Integer promptEvalCount;

    /**
     * Number of tokens in response.
     */
    @JsonProperty("eval_count")
    private Integer evalCount;

    /**
     * Context window for next prediction.
     */
    @JsonProperty("context")
    private java.util.List<Integer> context;
}
