package com.vishnu.code_review_assistant.exception;

/**
 * Exception thrown during Qdrant vector database operations.
 * Includes flag for graceful degradation (vector memory is optional).
 */
public class QdrantException extends CodeReviewException {
    
    private static final long serialVersionUID = 1L;
    
    private final boolean gracefullyDegradable;
    private final String operationType;

    public QdrantException(String message) {
        this(message, true, "UNKNOWN");
    }

    public QdrantException(String message, boolean gracefullyDegradable, String operationType) {
        super(message, "QDRANT_ERROR", 503);
        this.gracefullyDegradable = gracefullyDegradable;
        this.operationType = operationType;
    }

    public QdrantException(String message, Throwable cause, boolean gracefullyDegradable) {
        super(message, "QDRANT_ERROR", 503, cause);
        this.gracefullyDegradable = gracefullyDegradable;
        this.operationType = "UNKNOWN";
    }

    public boolean isGracefullyDegradable() {
        return gracefullyDegradable;
    }

    public String getOperationType() {
        return operationType;
    }
}
