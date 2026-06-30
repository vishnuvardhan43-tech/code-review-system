package com.vishnu.code_review_assistant.exception;

/**
 * Exception thrown during Ollama LLM inference operations.
 * Distinguishes transient (retryable) from permanent errors.
 */
public class OllamaException extends CodeReviewException {
    
    private static final long serialVersionUID = 1L;
    
    private final boolean transientError;
    private final int retryAttempt;
    private final long responseTimeMs;

    public OllamaException(String message, boolean transientError) {
        this(message, transientError, 0, -1);
    }

    public OllamaException(String message, boolean transientError, int retryAttempt, long responseTimeMs) {
        super(message, "OLLAMA_ERROR", 503);
        this.transientError = transientError;
        this.retryAttempt = retryAttempt;
        this.responseTimeMs = responseTimeMs;
    }

    public OllamaException(String message, Throwable cause, boolean transientError) {
        super(message, "OLLAMA_ERROR", 503, cause);
        this.transientError = transientError;
        this.retryAttempt = 0;
        this.responseTimeMs = -1;
    }

    public boolean isTransientError() {
        return transientError;
    }

    public int getRetryAttempt() {
        return retryAttempt;
    }

    public long getResponseTimeMs() {
        return responseTimeMs;
    }
}
