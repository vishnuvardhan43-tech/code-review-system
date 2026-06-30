package com.vishnu.code_review_assistant.ai.model;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Slf4j
@Component
public class ModelHealthCache {

    private static final Duration HEALTH_TTL = Duration.ofMinutes(5);
    private static final long INITIAL_RECHECK_MS = 30_000;

    private final Map<String, ModelHealth> cache = new ConcurrentHashMap<>();

    public void markAvailable(String modelName) {
        cache.put(modelName, new ModelHealth(true, Instant.now(), Instant.now()));
        log.debug("Model health cached: {} = available", modelName);
    }

    public void markUnavailable(String modelName) {
        cache.put(modelName, new ModelHealth(false, Instant.now(), Instant.now()));
        log.warn("Model health cached: {} = unavailable (will recheck in {}ms)",
                modelName, INITIAL_RECHECK_MS);
    }

    public boolean isAvailable(String modelName) {
        ModelHealth health = cache.get(modelName);
        if (health == null) return true;

        if (!health.available && Duration.between(health.lastChecked, Instant.now()).toMillis() < INITIAL_RECHECK_MS) {
            return false;
        }

        if (Duration.between(health.lastChecked, Instant.now()).compareTo(HEALTH_TTL) > 0) {
            cache.remove(modelName);
            return true;
        }

        return health.available;
    }

    public void invalidate(String modelName) {
        cache.remove(modelName);
    }

    public void clear() {
        cache.clear();
    }

    private record ModelHealth(boolean available, Instant lastUpdated, Instant lastChecked) {}
}
