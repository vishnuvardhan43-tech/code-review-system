package com.vishnu.code_review_assistant.dto.dashboard;

import java.util.List;

public record SystemHealthDTO(
        ComponentHealth backend,
        ComponentHealth ollama,
        ComponentHealth qdrant,
        ComponentHealth gitHubApi,
        RateLimitHealth gitHubRateLimit,
        AsyncHealth asyncExecutor
) {
    public record ComponentHealth(
            String name,
            String status,
            long lastChecked,
            String details
    ) {}

    public record RateLimitHealth(
            String status,
            int remaining,
            int limit,
            long resetEpoch,
            boolean isHealthy
    ) {}

    public record AsyncHealth(
            String status,
            int activeThreads,
            int poolSize,
            int queueSize,
            int corePoolSize,
            int maxPoolSize
    ) {}
}
