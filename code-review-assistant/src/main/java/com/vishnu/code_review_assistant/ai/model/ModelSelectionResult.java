package com.vishnu.code_review_assistant.ai.model;

import java.util.List;

public record ModelSelectionResult(
        ModelProfile selectedModel,
        List<ModelCapability> requiredCapabilities,
        String decisionReason,
        List<String> fallbackChain,
        boolean usedFallback
) {
    public static ModelSelectionResult fresh(ModelProfile model, List<ModelCapability> required, String reason) {
        return new ModelSelectionResult(model, required, reason, List.of(), false);
    }

    public static ModelSelectionResult fallback(ModelProfile model, String reason, List<String> chain) {
        return new ModelSelectionResult(model, List.of(), reason, chain, true);
    }

    public String modelName() {
        return selectedModel != null ? selectedModel.name() : "unknown";
    }

    public boolean hasModel() {
        return selectedModel != null;
    }
}
