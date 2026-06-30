package com.vishnu.code_review_assistant.exception;

/**
 * Base exception for all code review platform domain errors.
 * All service exceptions extend this for consistent error handling.
 */
public class CodeReviewException extends RuntimeException {
    
    private static final long serialVersionUID = 1L;
    
    private final String errorCode;
    private final int httpStatusCode;

    public CodeReviewException(String message) {
        this(message, "INTERNAL_ERROR", 500);
    }

    public CodeReviewException(String message, String errorCode) {
        this(message, errorCode, 500);
    }

    public CodeReviewException(String message, String errorCode, int httpStatusCode) {
        super(message);
        this.errorCode = errorCode;
        this.httpStatusCode = httpStatusCode;
    }

    public CodeReviewException(String message, Throwable cause) {
        this(message, "INTERNAL_ERROR", 500, cause);
    }

    public CodeReviewException(String message, String errorCode, int httpStatusCode, Throwable cause) {
        super(message, cause);
        this.errorCode = errorCode;
        this.httpStatusCode = httpStatusCode;
    }

    public String getErrorCode() {
        return errorCode;
    }

    public int getHttpStatusCode() {
        return httpStatusCode;
    }
}
