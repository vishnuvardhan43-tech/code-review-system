package com.vishnu.code_review_assistant.exception;

/**
 * Exception thrown during webhook processing (signature validation, payload parsing, etc.).
 */
public class WebhookException extends CodeReviewException {
    
    private static final long serialVersionUID = 1L;
    
    private final String webhookEventId;
    private final String validationFailureReason;

    public WebhookException(String message) {
        this(message, null, null);
    }

    public WebhookException(String message, String webhookEventId, String validationFailureReason) {
        super(message, "WEBHOOK_ERROR", 400);
        this.webhookEventId = webhookEventId;
        this.validationFailureReason = validationFailureReason;
    }

    public WebhookException(String message, Throwable cause) {
        super(message, "WEBHOOK_ERROR", 400, cause);
        this.webhookEventId = null;
        this.validationFailureReason = null;
    }

    public String getWebhookEventId() {
        return webhookEventId;
    }

    public String getValidationFailureReason() {
        return validationFailureReason;
    }
}
