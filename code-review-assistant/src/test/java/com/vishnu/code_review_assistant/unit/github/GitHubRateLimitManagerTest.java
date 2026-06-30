package com.vishnu.code_review_assistant.unit.github;

import com.vishnu.code_review_assistant.github.GitHubRateLimitManager;
import com.vishnu.code_review_assistant.github.RateLimitDecision;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class GitHubRateLimitManagerTest {

    private GitHubRateLimitManager manager;

    @BeforeEach
    void setUp() {
        manager = new GitHubRateLimitManager();
    }

    @Test
    void shouldAllowProceedWithFullLimits() {
        RateLimitDecision decision = manager.decide(GitHubRateLimitManager.RequestPriority.NORMAL);
        assertEquals(RateLimitDecision.PROCEED, decision);
    }

    @Test
    void shouldRejectWhenExhausted() {
        manager.update(0, 5000, System.currentTimeMillis() / 1000 + 3600);
        RateLimitDecision decision = manager.decide(GitHubRateLimitManager.RequestPriority.NORMAL);
        assertEquals(RateLimitDecision.REJECT, decision);
    }

    @Test
    void shouldDelayCriticalAtVeryLowLimits() {
        manager.update(5, 5000, System.currentTimeMillis() / 1000 + 3600);
        RateLimitDecision decision = manager.decide(GitHubRateLimitManager.RequestPriority.CRITICAL);
        assertEquals(RateLimitDecision.DELAY, decision);
    }

    @Test
    void shouldRejectBackgroundAtLowLimits() {
        manager.update(80, 5000, System.currentTimeMillis() / 1000 + 3600);
        RateLimitDecision decision = manager.decide(GitHubRateLimitManager.RequestPriority.BACKGROUND);
        assertEquals(RateLimitDecision.REJECT, decision);
    }

    @Test
    void shouldTrackRemaining() {
        manager.update(4500, 5000, System.currentTimeMillis() / 1000 + 3600);
        assertEquals(4500, manager.getRemaining());
        assertEquals(5000, manager.getLimit());
        assertTrue(manager.isHealthy());
    }

    @Test
    void shouldReportUnhealthyWhenLow() {
        manager.update(5, 5000, System.currentTimeMillis() / 1000 + 3600);
        assertFalse(manager.isHealthy());
    }

    @Test
    void shouldReturnBackoff() {
        long resetEpoch = System.currentTimeMillis() / 1000 + 60;
        manager.update(100, 5000, resetEpoch);
        long backoff = manager.getBackoffMillis();
        assertTrue(backoff > 0);
        assertTrue(backoff <= 90_000);
    }

    @Test
    void shouldDetectReset() {
        manager.update(100, 5000, System.currentTimeMillis() / 1000 - 10);
        assertTrue(manager.hasResetOccurred());
    }

    @Test
    void shouldNotDetectResetForFuture() {
        manager.update(100, 5000, System.currentTimeMillis() / 1000 + 3600);
        assertFalse(manager.hasResetOccurred());
    }
}
