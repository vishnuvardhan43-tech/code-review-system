package com.vishnu.code_review_assistant.entity;

/**
 * Review task lifecycle states.
 * Manages unidirectional state transitions:
 * RECEIVED → PROCESSING → AI_ANALYZING → GENERATING_REVIEW → POSTING_TO_GITHUB → COMPLETED
 * Any state → FAILED, any non-terminal → STALE
 * FAILED → RETRYING → PROCESSING
 *
 * Terminal states: COMPLETED, FAILED, STALE, SUPERSEDED
 * Retryable state: FAILED (transition to RETRYING triggers re-processing)
 */
public enum ReviewStatus {

    RECEIVED,

    PROCESSING,

    AI_ANALYZING,

    GENERATING_REVIEW,

    POSTING_TO_GITHUB,

    RETRYING,

    COMPLETED,

    FAILED,

    STALE,

    SUPERSEDED
}
