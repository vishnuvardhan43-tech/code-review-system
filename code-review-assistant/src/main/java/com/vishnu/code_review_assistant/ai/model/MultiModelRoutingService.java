package com.vishnu.code_review_assistant.ai.model;

import com.vishnu.code_review_assistant.ai.prompt.ReviewStrategy;
import com.vishnu.code_review_assistant.config.OllamaProperties;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static com.vishnu.code_review_assistant.ai.model.ModelCapability.*;

@Slf4j
@Service
public class MultiModelRoutingService {

    private static final Map<ReviewStrategy, List<ModelCapability>> STRATEGY_CAPABILITIES =
            new LinkedHashMap<>();

    static {
        STRATEGY_CAPABILITIES.put(ReviewStrategy.SECURITY_FOCUSED, List.of(SECURITY_AUDIT, CODE_REVIEW));
        STRATEGY_CAPABILITIES.put(ReviewStrategy.PERFORMANCE_FOCUSED, List.of(PERFORMANCE_ANALYSIS, CODE_REVIEW));
        STRATEGY_CAPABILITIES.put(ReviewStrategy.MAINTAINABILITY_FOCUSED, List.of(CODE_QUALITY, CODE_REVIEW));
        STRATEGY_CAPABILITIES.put(ReviewStrategy.ARCHITECTURE_FOCUSED, List.of(ARCHITECTURE_EVAL, CODE_REVIEW));
        STRATEGY_CAPABILITIES.put(ReviewStrategy.QUICK_REVIEW, List.of(QUICK_REVIEW));
        STRATEGY_CAPABILITIES.put(ReviewStrategy.FULL_REVIEW, List.of(CODE_REVIEW, CODE_QUALITY, ARCHITECTURE_EVAL));
    }

    private final OllamaProperties ollamaProperties;
    private final ModelHealthCache healthCache;

    private List<ModelProfile> configuredModels;

    public MultiModelRoutingService(OllamaProperties ollamaProperties,
                                     ModelHealthCache healthCache) {
        this.ollamaProperties = ollamaProperties;
        this.healthCache = healthCache;
    }

    @PostConstruct
    public void init() {
        this.configuredModels = buildDefaultProfiles();
        log.info("Multi-Model Routing initialized with {} model profiles", configuredModels.size());
        configuredModels.forEach(m ->
                log.debug("  Model: {} (capabilities: {}, priority: {})",
                        m.name(), m.capabilities(), m.priority()));
    }

    public ModelSelectionResult resolve(ReviewStrategy strategy) {
        List<ModelCapability> required = STRATEGY_CAPABILITIES
                .getOrDefault(strategy, List.of(CODE_REVIEW));

        List<ModelProfile> sorted = configuredModels.stream()
                .filter(m -> healthCache.isAvailable(m.name()))
                .sorted(Comparator.comparingInt(ModelProfile::priority))
                .toList();

        List<String> attemptedChain = new ArrayList<>();

        for (ModelProfile model : sorted) {
            attemptedChain.add(model.name());
            if (model.hasAllCapabilities(required)) {
                log.info("Model selected: {} for strategy {} (capabilities: {})",
                        model.name(), strategy, required);
                return ModelSelectionResult.fresh(model, required,
                        "Strategy=" + strategy + " → " + model.name());
            }
        }

        for (ModelProfile model : sorted) {
            if (model.hasAnyCapability(required)) {
                log.info("Model selected (partial): {} for strategy {} (partial capabilities)",
                        model.name(), strategy);
                return ModelSelectionResult.fresh(model, required,
                        "Partial capability match: " + model.name());
            }
        }

        ModelProfile defaultModel = sorted.isEmpty() ? null : sorted.get(0);
        if (defaultModel == null) {
            defaultModel = buildDefaultProfiles().get(0);
            healthCache.markAvailable(defaultModel.name());
        }

        log.warn("No model with required capabilities for strategy {}; using default: {}",
                strategy, defaultModel.name());
        return ModelSelectionResult.fallback(defaultModel,
                "No capability match → " + defaultModel.name(), attemptedChain);
    }

    public List<ModelProfile> getAvailableModels() {
        return configuredModels.stream()
                .filter(m -> healthCache.isAvailable(m.name()))
                .toList();
    }

    public void registerModel(ModelProfile profile) {
        List<ModelProfile> updated = new ArrayList<>(configuredModels);
        updated.removeIf(m -> m.name().equals(profile.name()));
        updated.add(profile);
        this.configuredModels = List.copyOf(updated);
        log.info("Model profile registered: {} (capabilities: {})",
                profile.name(), profile.capabilities());
    }

    public void reportFailure(String modelName) {
        healthCache.markUnavailable(modelName);
    }

    private List<ModelProfile> buildDefaultProfiles() {
        String primaryModel = ollamaProperties.getModel();
        return List.of(
                new ModelProfile(primaryModel, primaryModel,
                        List.of(CODE_REVIEW, SECURITY_AUDIT, PERFORMANCE_ANALYSIS,
                                CODE_QUALITY, ARCHITECTURE_EVAL, QUICK_REVIEW),
                        ollamaProperties.getNumPredict() * 4,
                        ollamaProperties.getNumPredict(),
                        1, ollamaProperties.getTemperature()),
                new ModelProfile("codellama:7b", "Code Llama 7B",
                        List.of(CODE_REVIEW, SECURITY_AUDIT, ARCHITECTURE_EVAL),
                        4096, 2048, 2, 0.2),
                new ModelProfile("deepseek-coder:1.3b", "DeepSeek Coder 1.3B (Quick)",
                        List.of(QUICK_REVIEW, CODE_REVIEW),
                        2048, 1024, 3, 0.3)
        );
    }
}
