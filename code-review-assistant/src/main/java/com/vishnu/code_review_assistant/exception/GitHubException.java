package com.vishnu.code_review_assistant.exception;

/**
 * Exception thrown during GitHub API operations.
 * Tracks rate limiting and authentication issues for retry decisions.
 */
public class GitHubException extends CodeReviewException {
    
    private static final long serialVersionUID = 1L;
    
    private final int rateLimitRemaining;
    private final long rateLimitResetAt;
    private final boolean authenticationFailure;

    public GitHubException(String message) {
        this(message, -1, -1, false);
    }

    public GitHubException(String message, int rateLimitRemaining, long rateLimitResetAt, boolean authenticationFailure) {
        super(message, "GITHUB_ERROR", 503);
        this.rateLimitRemaining = rateLimitRemaining;
        this.rateLimitResetAt = rateLimitResetAt;
        this.authenticationFailure = authenticationFailure;
    }

    public GitHubException(String message, Throwable cause) {
        super(message, "GITHUB_ERROR", 503, cause);
        this.rateLimitRemaining = -1;
        this.rateLimitResetAt = -1;
        this.authenticationFailure = false;
    }

    public int getRateLimitRemaining() {
        return rateLimitRemaining;
    }

    public long getRateLimitResetAt() {
        return rateLimitResetAt;
    }

    public boolean isAuthenticationFailure() {
        return authenticationFailure;
    }
}
