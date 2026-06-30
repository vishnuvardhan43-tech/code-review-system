package com.vishnu.code_review_assistant.exception;

import com.vishnu.code_review_assistant.entity.ReviewStatus;

public class InvalidTaskStatusTransitionException extends CodeReviewException {

    private final ReviewStatus currentStatus;
    private final ReviewStatus attemptedStatus;
    private final String taskId;

    public InvalidTaskStatusTransitionException(ReviewStatus current, ReviewStatus attempted, String taskId) {
        super(
                "Invalid task status transition: " + current + " -> " + attempted + " for task " + taskId,
                "INVALID_STATUS_TRANSITION",
                409
        );
        this.currentStatus = current;
        this.attemptedStatus = attempted;
        this.taskId = taskId;
    }

    public ReviewStatus getCurrentStatus() {
        return currentStatus;
    }

    public ReviewStatus getAttemptedStatus() {
        return attemptedStatus;
    }

    public String getTaskId() {
        return taskId;
    }
}
