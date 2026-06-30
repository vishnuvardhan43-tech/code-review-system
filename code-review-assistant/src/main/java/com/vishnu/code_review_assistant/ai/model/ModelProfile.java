package com.vishnu.code_review_assistant.ai.model;

import java.util.List;

public record ModelProfile(
        String name,
        String displayName,
        List<ModelCapability> capabilities,
        int contextWindow,
        int maxTokens,
        int priority,
        double temperature
) {
    public boolean hasCapability(ModelCapability capability) {
        return capabilities.contains(capability);
    }

    public boolean hasAllCapabilities(List<ModelCapability> required) {
        return capabilities.containsAll(required);
    }

    public boolean hasAnyCapability(List<ModelCapability> desired) {
        return desired.stream().anyMatch(capabilities::contains);
    }
}
