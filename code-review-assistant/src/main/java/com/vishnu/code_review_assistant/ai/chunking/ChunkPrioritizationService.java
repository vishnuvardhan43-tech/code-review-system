package com.vishnu.code_review_assistant.ai.chunking;

import com.vishnu.code_review_assistant.ai.TokenBudgetService;
import com.vishnu.code_review_assistant.dto.ai.RankedChunkDTO;
import com.vishnu.code_review_assistant.dto.ai.SemanticChunkDTO;
import com.vishnu.code_review_assistant.util.TokenEstimator;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

@Slf4j
@Service
public class ChunkPrioritizationService {

    private final TokenEstimator tokenEstimator;
    private final TokenBudgetService tokenBudgetService;

    public ChunkPrioritizationService(TokenEstimator tokenEstimator,
                                       TokenBudgetService tokenBudgetService) {
        this.tokenEstimator = tokenEstimator;
        this.tokenBudgetService = tokenBudgetService;
    }

    public List<SemanticChunkDTO> prioritize(List<RankedChunkDTO> rankedChunks, int tokenBudget,
                                              String correlationId) {
        if (rankedChunks == null || rankedChunks.isEmpty()) {
            log.info("[{}] No chunks to prioritize", correlationId);
            return Collections.emptyList();
        }

        int accumulatedTokens = 0;
        List<SemanticChunkDTO> selected = new ArrayList<>();
        List<RankedChunkDTO> dropped = new ArrayList<>();

        for (RankedChunkDTO ranked : rankedChunks) {
            int chunkTokens = ranked.getChunk().getEstimatedTokens();
            int effectiveTokenCost = chunkTokens + tokenBudgetService.getOverlapTokens();

            if (accumulatedTokens + effectiveTokenCost <= tokenBudget) {
                selected.add(ranked.getChunk());
                accumulatedTokens += effectiveTokenCost;
            } else {
                dropped.add(ranked);
                log.warn("[{}] Chunk dropped (budget) - File: {}, Type: {}, Tokens: {}, Score: {:.2f}",
                        correlationId, ranked.getChunk().getFilePath(),
                        ranked.getChunk().getChunkType(), chunkTokens,
                        ranked.getRelevanceScore());
            }
        }

        if (selected.isEmpty() && !rankedChunks.isEmpty()) {
            RankedChunkDTO lowest = rankedChunks.get(rankedChunks.size() - 1);
            log.warn("[{}] CRITICAL: No chunks fit budget, forcing lowest-priority chunk: {}",
                    correlationId, lowest.getChunk().getFilePath());
            selected.add(lowest.getChunk());
        }

        log.info("[{}] Chunk prioritization - Input: {}, Selected: {}, Dropped: {}, Budget: {}, Used: {}",
                correlationId, rankedChunks.size(), selected.size(), dropped.size(),
                tokenBudget, accumulatedTokens);

        return selected;
    }
}
