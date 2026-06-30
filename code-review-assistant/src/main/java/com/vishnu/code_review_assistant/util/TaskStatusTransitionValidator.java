package com.vishnu.code_review_assistant.util;

import com.vishnu.code_review_assistant.entity.ReviewStatus;
import com.vishnu.code_review_assistant.exception.InvalidTaskStatusTransitionException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.EnumMap;
import java.util.Map;
import java.util.Set;

@Slf4j
@Component
public class TaskStatusTransitionValidator {

    private static final Set<ReviewStatus> TERMINAL_STATES = Set.of(
            ReviewStatus.COMPLETED,
            ReviewStatus.FAILED,
            ReviewStatus.STALE,
            ReviewStatus.SUPERSEDED
    );

    private static final Set<ReviewStatus> RETRYABLE_STATES = Set.of(
            ReviewStatus.FAILED
    );

    private final Map<ReviewStatus, Set<ReviewStatus>> allowedTransitions;

    public TaskStatusTransitionValidator() {
        this.allowedTransitions = new EnumMap<>(ReviewStatus.class);
        buildTransitionMap();
    }

    private void buildTransitionMap() {
        allowedTransitions.put(ReviewStatus.RECEIVED, Set.of(
                ReviewStatus.PROCESSING,
                ReviewStatus.FAILED,
                ReviewStatus.STALE,
                ReviewStatus.SUPERSEDED
        ));
        allowedTransitions.put(ReviewStatus.PROCESSING, Set.of(
                ReviewStatus.AI_ANALYZING,
                ReviewStatus.FAILED,
                ReviewStatus.STALE,
                ReviewStatus.SUPERSEDED
        ));
        allowedTransitions.put(ReviewStatus.AI_ANALYZING, Set.of(
                ReviewStatus.GENERATING_REVIEW,
                ReviewStatus.FAILED,
                ReviewStatus.STALE,
                ReviewStatus.SUPERSEDED
        ));
        allowedTransitions.put(ReviewStatus.GENERATING_REVIEW, Set.of(
                ReviewStatus.POSTING_TO_GITHUB,
                ReviewStatus.FAILED,
                ReviewStatus.STALE,
                ReviewStatus.SUPERSEDED
        ));
        allowedTransitions.put(ReviewStatus.POSTING_TO_GITHUB, Set.of(
                ReviewStatus.COMPLETED,
                ReviewStatus.FAILED,
                ReviewStatus.STALE,
                ReviewStatus.SUPERSEDED
        ));
        allowedTransitions.put(ReviewStatus.FAILED, Set.of(
                ReviewStatus.RETRYING,
                ReviewStatus.STALE,
                ReviewStatus.SUPERSEDED
        ));
        allowedTransitions.put(ReviewStatus.RETRYING, Set.of(
                ReviewStatus.PROCESSING,
                ReviewStatus.FAILED,
                ReviewStatus.STALE,
                ReviewStatus.SUPERSEDED
        ));
        allowedTransitions.put(ReviewStatus.COMPLETED, Set.of());
        allowedTransitions.put(ReviewStatus.STALE, Set.of());
        allowedTransitions.put(ReviewStatus.SUPERSEDED, Set.of());
    }

    public boolean isValidTransition(ReviewStatus current, ReviewStatus next) {
        Set<ReviewStatus> allowed = allowedTransitions.get(current);
        return allowed != null && allowed.contains(next);
    }

    public void validateTransition(ReviewStatus current, ReviewStatus next, String taskId) {
        if (current == next) {
            log.warn("[{}] No-op status transition: {} -> {}", taskId, current, next);
            return;
        }

        if (!isValidTransition(current, next)) {
            throw new InvalidTaskStatusTransitionException(current, next, taskId);
        }

        log.debug("[{}] Status transition validated: {} -> {}", taskId, current, next);
    }

    public boolean isTerminalState(ReviewStatus status) {
        return TERMINAL_STATES.contains(status);
    }

    public boolean isRetryableState(ReviewStatus status) {
        return RETRYABLE_STATES.contains(status);
    }

    public boolean canTransitionToProcessing(ReviewStatus status) {
        return status == ReviewStatus.RECEIVED || status == ReviewStatus.RETRYING;
    }
}
