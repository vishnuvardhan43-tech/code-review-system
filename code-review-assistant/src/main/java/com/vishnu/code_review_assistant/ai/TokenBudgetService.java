package com.vishnu.code_review_assistant.ai;

import com.vishnu.code_review_assistant.github.RoutingDecision;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.Map;

@Slf4j
@Service
public class TokenBudgetService {

    static final int SYSTEM_PROMPT_ESTIMATE = 200;
    static final int INSTRUCTION_ESTIMATE = 300;
    static final int RESPONSE_BUDGET = 500;
    static final int SAFETY_MARGIN = 200;
    static final int INCREMENTAL_BONUS = 600;

    private static final Map<String, Integer> MODEL_MAX_CONTEXT = Map.of(
            "deepseek-coder", 4096,
            "deepseek-coder:6.7b", 4096,
            "deepseek-coder:33b", 16384,
            "codellama", 16384,
            "codellama:7b", 16384,
            "codellama:34b", 16384,
            "llama3", 8192,
            "default", 4096
    );

    public int calculateAvailableChunkBudget(String modelName) {
        int maxContext = MODEL_MAX_CONTEXT.getOrDefault(modelName, MODEL_MAX_CONTEXT.get("default"));
        return maxContext - SYSTEM_PROMPT_ESTIMATE - INSTRUCTION_ESTIMATE - RESPONSE_BUDGET - SAFETY_MARGIN;
    }

    public int calculateBudget(RoutingDecision decision, String modelName) {
        int base = calculateAvailableChunkBudget(modelName);

        if (decision == RoutingDecision.INCREMENTAL) {
            int withBonus = base + INCREMENTAL_BONUS;
            log.debug("Incremental review token budget: {} (base: {} + bonus: {})",
                    withBonus, base, INCREMENTAL_BONUS);
            return withBonus;
        }

        log.debug("Full review token budget: {}", base);
        return base;
    }

    public int getMaxChunkTokens() {
        return 1000;
    }

    public int getOverlapTokens() {
        return 150;
    }

    public boolean isWithinBudget(int totalTokens, int budget) {
        return totalTokens <= budget;
    }

    public int enforceHardLimit(int requested, int hardLimit) {
        return Math.min(requested, hardLimit);
    }

    public int getSafeResponseBudget() {
        return RESPONSE_BUDGET;
    }
}
