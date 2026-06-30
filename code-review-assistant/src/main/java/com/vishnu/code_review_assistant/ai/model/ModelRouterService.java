package com.vishnu.code_review_assistant.ai.model;

import com.vishnu.code_review_assistant.ai.prompt.ReviewStrategy;
import com.vishnu.code_review_assistant.config.OllamaProperties;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

@Slf4j
@Service
public class ModelRouterService {

    private final OllamaProperties ollamaProperties;
    private final MultiModelRoutingService multiModelRoutingService;

    public ModelRouterService(OllamaProperties ollamaProperties,
                               MultiModelRoutingService multiModelRoutingService) {
        this.ollamaProperties = ollamaProperties;
        this.multiModelRoutingService = multiModelRoutingService;
    }

    public String resolveReviewModel() {
        return ollamaProperties.getModel();
    }

    public String resolveReviewModel(ReviewStrategy strategy) {
        ModelSelectionResult result = multiModelRoutingService.resolve(strategy);
        if (result.usedFallback()) {
            log.warn("Fallback model used: {} (reason: {})",
                    result.modelName(), result.decisionReason());
        }
        return result.modelName();
    }

    public String resolveEmbeddingModel() {
        return ollamaProperties.getEmbeddingModel();
    }

    public String resolveReviewModel(String repository, Integer prNumber) {
        return resolveReviewModel();
    }

    public boolean isModelAvailable(String modelName) {
        return multiModelRoutingService.getAvailableModels().stream()
                .anyMatch(m -> m.name().equals(modelName));
    }
}
