package com.vishnu.code_review_assistant.ai.prompt;

public enum ReviewStrategy {

    SECURITY_FOCUSED,
    PERFORMANCE_FOCUSED,
    MAINTAINABILITY_FOCUSED,
    ARCHITECTURE_FOCUSED,
    QUICK_REVIEW,
    FULL_REVIEW;

    public boolean isFocused() {
        return this != QUICK_REVIEW && this != FULL_REVIEW;
    }

    public boolean isQuick() {
        return this == QUICK_REVIEW;
    }
}
