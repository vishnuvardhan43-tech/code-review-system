package com.vishnu.code_review_assistant.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;
import lombok.Data;

/**
 * Configuration properties for Qdrant vector database.
 * Loaded from application.yml: integration.qdrant.*
 */
@Data
@Component
@ConfigurationProperties(prefix = "integration.qdrant")
public class QdrantProperties {
    
    private String baseUrl = "http://localhost:6333";
    
    private String apiKey = "";
    
    /**
     * Collection name for storing code review vectors.
     */
    private String collectionName = "code-reviews";
    
    /**
     * Vector embedding dimension (matching embedding model output).
     */
    private int vectorDimension = 384;
    
    /**
     * Timeout for Qdrant API calls.
     */
    private int timeoutSeconds = 30;
    
    /**
     * Connection timeout for establishing connection.
     */
    private int connectionTimeoutSeconds = 10;
    
    /**
     * Enable vector memory operations (can be disabled for MVP).
     */
    private boolean enabled = true;
    
    /**
     * Graceful degradation: continue reviews if Qdrant is unavailable.
     */
    private boolean gracefulDegradation = true;
    
    /**
     * Number of similar patterns to retrieve during context enrichment.
     */
    private int similaritySearchLimit = 3;
    
    /**
     * Minimum similarity score (0-1) for relevant patterns.
     */
    private double similarityThreshold = 0.7;
}
