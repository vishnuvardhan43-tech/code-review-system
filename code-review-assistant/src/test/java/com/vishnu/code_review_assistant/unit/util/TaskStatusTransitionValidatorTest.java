package com.vishnu.code_review_assistant.unit.util;

import com.vishnu.code_review_assistant.entity.ReviewStatus;
import com.vishnu.code_review_assistant.util.TaskStatusTransitionValidator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class TaskStatusTransitionValidatorTest {

    private TaskStatusTransitionValidator validator;

    @BeforeEach
    void setUp() {
        validator = new TaskStatusTransitionValidator();
    }

    @Test
    void shouldAllowValidTransition() {
        assertDoesNotThrow(() ->
                validator.validateTransition(ReviewStatus.RECEIVED, ReviewStatus.PROCESSING, "task-1"));
    }

    @Test
    void shouldThrowOnInvalidTransition() {
        assertThrows(com.vishnu.code_review_assistant.exception.InvalidTaskStatusTransitionException.class,
                () -> validator.validateTransition(ReviewStatus.COMPLETED, ReviewStatus.PROCESSING, "task-1"));
    }

    @Test
    void shouldAllowRetryFlow() {
        assertDoesNotThrow(() ->
                validator.validateTransition(ReviewStatus.FAILED, ReviewStatus.RETRYING, "task-1"));
        assertDoesNotThrow(() ->
                validator.validateTransition(ReviewStatus.RETRYING, ReviewStatus.PROCESSING, "task-1"));
    }

    @Test
    void shouldAllowStaleTransition() {
        assertDoesNotThrow(() ->
                validator.validateTransition(ReviewStatus.PROCESSING, ReviewStatus.STALE, "task-1"));
    }

    @Test
    void shouldAllowSupersededTransition() {
        assertDoesNotThrow(() ->
                validator.validateTransition(ReviewStatus.PROCESSING, ReviewStatus.SUPERSEDED, "task-1"));
    }

    @Test
    void shouldRejectSupersededToProcessing() {
        assertThrows(com.vishnu.code_review_assistant.exception.InvalidTaskStatusTransitionException.class,
                () -> validator.validateTransition(ReviewStatus.SUPERSEDED, ReviewStatus.PROCESSING, "task-1"));
    }

    @Test
    void shouldRejectStaleToCompleted() {
        assertThrows(com.vishnu.code_review_assistant.exception.InvalidTaskStatusTransitionException.class,
                () -> validator.validateTransition(ReviewStatus.STALE, ReviewStatus.COMPLETED, "task-1"));
    }

    @Test
    void shouldThrowOnNullFromStatus() {
        assertThrows(com.vishnu.code_review_assistant.exception.InvalidTaskStatusTransitionException.class,
                () -> validator.validateTransition(null, ReviewStatus.PROCESSING, "task-1"));
    }

    @Test
    void shouldThrowOnNullToStatus() {
        assertThrows(NullPointerException.class,
                () -> validator.validateTransition(ReviewStatus.RECEIVED, null, "task-1"));
    }
}
