package com.vishnu.code_review_assistant.github;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

@Slf4j
@Component
public class GitHubRateLimitManager {

    private static final int DEFAULT_LIMIT = 5000;
    private static final int CRITICAL_THRESHOLD = 10;
    private static final int NORMAL_THRESHOLD = 100;
    private static final int MAX_BACKOFF_SECONDS = 60;

    private final AtomicInteger remaining = new AtomicInteger(DEFAULT_LIMIT);
    private final AtomicInteger limit = new AtomicInteger(DEFAULT_LIMIT);
    private final AtomicLong resetEpoch = new AtomicLong(0);
    private final AtomicLong lastUpdated = new AtomicLong(0);

    public void update(int newRemaining, int newLimit, long newResetEpoch) {
        remaining.set(newRemaining);
        limit.set(newLimit);
        resetEpoch.set(newResetEpoch);
        lastUpdated.set(System.currentTimeMillis());

        if (newRemaining < 100) {
            log.warn("GitHub rate-limit low: {}/{} remaining, reset at epoch {}",
                    newRemaining, newLimit, newResetEpoch);
        }
    }

    public RateLimitDecision decide(RequestPriority priority) {
        int currentRemaining = remaining.get();

        if (currentRemaining <= 0) {
            log.warn("GitHub rate-limit exhausted");
            return RateLimitDecision.REJECT;
        }

        return switch (priority) {
            case CRITICAL -> {
                if (currentRemaining <= CRITICAL_THRESHOLD) {
                    log.warn("Rate-limit critical: {} remaining, delaying critical request", currentRemaining);
                    yield RateLimitDecision.DELAY;
                }
                yield RateLimitDecision.PROCEED;
            }
            case NORMAL -> {
                if (currentRemaining <= CRITICAL_THRESHOLD) {
                    yield RateLimitDecision.REJECT;
                } else if (currentRemaining <= NORMAL_THRESHOLD) {
                    yield RateLimitDecision.DELAY;
                }
                yield RateLimitDecision.PROCEED;
            }
            case BACKGROUND -> {
                if (currentRemaining <= NORMAL_THRESHOLD) {
                    yield RateLimitDecision.REJECT;
                } else if (currentRemaining <= NORMAL_THRESHOLD * 2) {
                    yield RateLimitDecision.DELAY;
                }
                yield RateLimitDecision.PROCEED;
            }
        };
    }

    public long getBackoffMillis() {
        long reset = resetEpoch.get();
        if (reset == 0) {
            return 1000;
        }
        long waitSeconds = Math.max(1, reset - (System.currentTimeMillis() / 1000));
        waitSeconds = Math.min(waitSeconds, MAX_BACKOFF_SECONDS);
        double jitter = 1.0 + (ThreadLocalRandom.current().nextDouble() * 0.5);
        return (long) (waitSeconds * 1000 * jitter);
    }

    public boolean hasResetOccurred() {
        long now = System.currentTimeMillis() / 1000;
        return resetEpoch.get() > 0 && now >= resetEpoch.get();
    }

    public int getRemaining() { return remaining.get(); }
    public int getLimit() { return limit.get(); }
    public long getResetEpoch() { return resetEpoch.get(); }
    public long getLastUpdated() { return lastUpdated.get(); }

    public boolean isHealthy() {
        return remaining.get() > CRITICAL_THRESHOLD;
    }

    public enum RequestPriority {
        CRITICAL,
        NORMAL,
        BACKGROUND
    }
}
