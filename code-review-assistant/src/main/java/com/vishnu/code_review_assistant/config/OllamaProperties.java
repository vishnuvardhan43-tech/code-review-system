package com.vishnu.code_review_assistant.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;
import lombok.Data;

/**
 * Configuration properties for Ollama LLM inference.
 * Loaded from application.yml: integration.ollama.*
 */
@Data
@Component
@ConfigurationProperties(prefix = "integration.ollama")
public class OllamaProperties {
    
    private String baseUrl = "http://localhost:11434";
    
    private String model = "deepseek-coder:6.7b";
    
    private int timeoutSeconds = 120;
    
    private int connectionTimeoutSeconds = 10;
    
    /**
     * Temperature controls randomness: 0.0 = deterministic, 1.0 = random.
     * For code reviews, lower values (0.2) produce consistent, deterministic output.
     */
    private double temperature = 0.2;
    
    /**
     * Top P controls diversity via nucleus sampling: 0.9 = 90% of probability mass.
     */
    private double topP = 0.9;
    
    /**
     * Maximum tokens to generate (context window limit).
     */
    private int numPredict = 2048;
    
    /**
     * Retry configuration.
     */
    private int maxRetries = 3;
    private int initialRetryDelayMs = 1000;
    private double retryBackoffMultiplier = 2.0;
    
    /**
     * Enable streaming responses (set to false for simpler handling).
     */
    private boolean streamResponses = false;

    /**
     * Embedding model for vector generation (separate from review model).
     * Should produce vectors matching Qdrant collection dimension (384).
     */
    private String embeddingModel = "all-minilm:l6-v2";

    /**
     * Vector dimension produced by embedding model.
     * Must match Qdrant collection vector dimension.
     */
    private int embeddingDimension = 384;
}
