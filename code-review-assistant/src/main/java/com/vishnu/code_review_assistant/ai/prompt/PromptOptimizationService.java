package com.vishnu.code_review_assistant.ai.prompt;

import com.vishnu.code_review_assistant.dto.ai.PromptSelectionResultDTO;
import com.vishnu.code_review_assistant.dto.ai.SemanticChunkDTO;
import com.vishnu.code_review_assistant.util.TokenEstimator;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

@Slf4j
@Service
public class PromptOptimizationService {

    private static final int MIN_CHUNKS_FORCE = 1;

    private final TokenEstimator tokenEstimator;

    public PromptOptimizationService(TokenEstimator tokenEstimator) {
        this.tokenEstimator = tokenEstimator;
    }

    public List<SemanticChunkDTO> optimize(List<SemanticChunkDTO> chunks,
                                            PromptSelectionResultDTO selection,
                                            int tokenBudget,
                                            String correlationId) {
        if (chunks == null || chunks.isEmpty()) {
            return List.of();
        }

        int totalTokens = chunks.stream()
                .mapToInt(SemanticChunkDTO::getEstimatedTokens)
                .sum();

        if (totalTokens <= tokenBudget) {
            log.debug("[{}] No optimization needed - {} tokens within budget of {}",
                    correlationId, totalTokens, tokenBudget);
            return chunks;
        }

        int beforeTokenCount = totalTokens;
        List<SemanticChunkDTO> optimized = new ArrayList<>(chunks);
        int attempts = 0;
        int maxAttempts = 3;

        while (getTotalTokens(optimized) > tokenBudget && attempts < maxAttempts) {
            optimized = truncateLowestPriority(optimized, tokenBudget);
            attempts++;
        }

        int afterTokenCount = getTotalTokens(optimized);

        if (optimized.isEmpty() && !chunks.isEmpty()) {
            log.warn("[{}] CRITICAL: All chunks truncated, forcing single chunk", correlationId);
            optimized.add(chunks.get(0));
        }

        if (!optimized.isEmpty() && getTotalTokens(optimized) > tokenBudget) {
            optimized = hardTruncate(optimized, tokenBudget);
        }

        int saved = beforeTokenCount - getTotalTokens(optimized);
        double reduction = beforeTokenCount > 0 ? (double) saved / beforeTokenCount : 0.0;

        log.info("[{}] Optimization complete - {}->{} tokens ({} saved, {}%), {}->{} chunks, budget={}",
                correlationId, beforeTokenCount, getTotalTokens(optimized), saved,
                String.format("%.1f", reduction * 100), chunks.size(), optimized.size(), tokenBudget);

        return optimized;
    }

    private List<SemanticChunkDTO> truncateLowestPriority(List<SemanticChunkDTO> chunks, int tokenBudget) {
        if (chunks.size() <= MIN_CHUNKS_FORCE) return chunks;

        String lowestFile = null;
        int lowestLines = Integer.MAX_VALUE;

        for (SemanticChunkDTO chunk : chunks) {
            int lineCount = chunk.getEndLine() - chunk.getStartLine();
            if (lineCount < lowestLines) {
                lowestLines = lineCount;
                lowestFile = chunk.getFilePath();
            }
        }

        if (lowestFile == null) return chunks;

        List<SemanticChunkDTO> result = new ArrayList<>();
        for (SemanticChunkDTO chunk : chunks) {
            if (chunk.getFilePath().equals(lowestFile)
                    && (chunk.getEndLine() - chunk.getStartLine()) == lowestLines) {
                continue;
            }
            result.add(chunk);
        }

        if (result.isEmpty()) {
            result.add(chunks.get(0));
        }

        return result;
    }

    private List<SemanticChunkDTO> hardTruncate(List<SemanticChunkDTO> chunks, int tokenBudget) {
        List<SemanticChunkDTO> result = new ArrayList<>();
        int accumulated = 0;

        for (SemanticChunkDTO chunk : chunks) {
            if (accumulated + chunk.getEstimatedTokens() <= tokenBudget || result.isEmpty()) {
                result.add(chunk);
                accumulated += chunk.getEstimatedTokens();
            }
        }

        return result;
    }

    private int getTotalTokens(List<SemanticChunkDTO> chunks) {
        return chunks.stream().mapToInt(SemanticChunkDTO::getEstimatedTokens).sum();
    }
}
