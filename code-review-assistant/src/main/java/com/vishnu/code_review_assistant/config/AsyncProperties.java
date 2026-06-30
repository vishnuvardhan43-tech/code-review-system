package com.vishnu.code_review_assistant.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;
import lombok.Data;

/**
 * Configuration properties for async task execution.
 * Loaded from application.yml: async.*
 * 
 * ThreadPoolTaskExecutor settings for CompletableFuture-based async processing.
 */
@Data
@Component
@ConfigurationProperties(prefix = "async")
public class AsyncProperties {
    
    /**
     * Core pool size (minimum threads kept alive).
     * Should match expected concurrent webhook loads.
     */
    private int corePoolSize = 5;
    
    /**
     * Maximum pool size (max threads to create under load).
     * Prevents unbounded thread creation.
     */
    private int maxPoolSize = 20;
    
    /**
     * Queue capacity (waiting tasks buffer).
     * -1 = unlimited (LinkedBlockingQueue).
     * Unlimited is acceptable for async processing patterns.
     */
    private int queueCapacity = -1;
    
    /**
     * Thread name prefix for debugging.
     */
    private String threadNamePrefix = "code-review-async-";
    
    /**
     * Keep-alive time for threads above core pool size (seconds).
     */
    private int keepAliveSeconds = 60;
    
    /**
     * Wait for completion on shutdown (seconds).
     */
    private int awaitTerminationSeconds = 60;
    
    /**
     * Whether to wait for tasks to complete on app shutdown.
     */
    private boolean waitForTasksOnShutdown = true;
}
