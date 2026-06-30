package com.vishnu.code_review_assistant.ai.prompt;

import com.vishnu.code_review_assistant.dto.CodeChangeDTO;
import com.vishnu.code_review_assistant.dto.ai.CompressionResultDTO;
import com.vishnu.code_review_assistant.dto.ai.PromptRouteDTO;
import com.vishnu.code_review_assistant.dto.ai.PromptSelectionResultDTO;
import com.vishnu.code_review_assistant.dto.ai.RankedChunkDTO;
import com.vishnu.code_review_assistant.dto.ai.SemanticChunkDTO;
import com.vishnu.code_review_assistant.github.SyncContext;
import com.vishnu.code_review_assistant.util.TokenEstimator;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;

@Slf4j
@Service
public class AdaptivePromptService {

    private final ReviewStrategyEngine reviewStrategyEngine;
    private final PromptSelectionEngine promptSelectionEngine;
    private final PromptRoutingService promptRoutingService;
    private final ContextCompressionService contextCompressionService;
    private final PromptOptimizationService promptOptimizationService;
    private final TokenEstimator tokenEstimator;

    public AdaptivePromptService(ReviewStrategyEngine reviewStrategyEngine,
                                  PromptSelectionEngine promptSelectionEngine,
                                  PromptRoutingService promptRoutingService,
                                  ContextCompressionService contextCompressionService,
                                  PromptOptimizationService promptOptimizationService,
                                  TokenEstimator tokenEstimator) {
        this.reviewStrategyEngine = reviewStrategyEngine;
        this.promptSelectionEngine = promptSelectionEngine;
        this.promptRoutingService = promptRoutingService;
        this.contextCompressionService = contextCompressionService;
        this.promptOptimizationService = promptOptimizationService;
        this.tokenEstimator = tokenEstimator;
    }

    public AdaptivePromptResult compose(String taskId,
                                         List<CodeChangeDTO> changes,
                                         List<SemanticChunkDTO> selectedChunks,
                                         List<RankedChunkDTO> rankedChunks,
                                         String repository,
                                         SyncContext syncContext,
                                         List<String> similarPatterns,
                                         int tokenBudget,
                                         String correlationId) {
        long startTime = System.currentTimeMillis();

        ReviewStrategy strategy = reviewStrategyEngine.select(
                changes, rankedChunks, repository, syncContext, correlationId);

        PromptSelectionResultDTO selection = promptSelectionEngine.select(
                strategy, rankedChunks, repository, tokenBudget, correlationId);

        PromptRouteDTO route = promptRoutingService.buildRoute(selection, repository);

        CompressionResultDTO compressionResult = contextCompressionService.compress(
                rankedChunks, selection, correlationId);

        List<SemanticChunkDTO> optimizedChunks = promptOptimizationService.optimize(
                compressionResult.getChunks(), selection, tokenBudget, correlationId);

        String compressedChanges = buildChangesText(optimizedChunks, selection);
        String similarPatternsText = buildSimilarPatternsText(similarPatterns);

        String finalPrompt = promptRoutingService.composeFinalPrompt(
                route, selection, compressedChanges, similarPatternsText);

        long duration = System.currentTimeMillis() - startTime;
        int promptTokens = tokenEstimator.estimate(finalPrompt);

        log.info("[{}] Adaptive prompt composed - strategy={}, layers={}, compression={}/{}, "
                        + "promptTokens={}, duration={}ms",
                correlationId, strategy, route.getTotalLayers(),
                compressionResult.getOriginalTokens(), compressionResult.getCompressedTokens(),
                promptTokens, duration);

        return new AdaptivePromptResult(finalPrompt, strategy, selection, route,
                compressionResult, optimizedChunks, promptTokens, duration);
    }

    private String buildChangesText(List<SemanticChunkDTO> chunks, PromptSelectionResultDTO selection) {
        if (chunks == null || chunks.isEmpty()) return "";

        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < chunks.size(); i++) {
            SemanticChunkDTO chunk = chunks.get(i);
            sb.append("### Chunk ").append(i + 1).append(": ").append(chunk.getFilePath()).append("\n");
            sb.append("Type: ").append(chunk.getChunkType()).append("\n");
            sb.append("Lines: ").append(chunk.getStartLine()).append("-").append(chunk.getEndLine()).append("\n");

            if (selection.getDetectedLanguage() != null) {
                sb.append("Language: ").append(chunk.getLanguage()).append("\n");
            }

            sb.append("\n```");
            sb.append(chunk.getLanguage() != null ? chunk.getLanguage().toLowerCase() : "diff");
            sb.append("\n").append(chunk.getContent()).append("\n```\n\n");
        }
        return sb.toString();
    }

    private String buildSimilarPatternsText(List<String> similarPatterns) {
        if (similarPatterns == null || similarPatterns.isEmpty()) return "";
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < similarPatterns.size(); i++) {
            sb.append(i + 1).append(". ").append(similarPatterns.get(i)).append("\n");
        }
        return sb.toString();
    }

    public record AdaptivePromptResult(
            String prompt,
            ReviewStrategy strategy,
            PromptSelectionResultDTO selection,
            PromptRouteDTO route,
            CompressionResultDTO compression,
            List<SemanticChunkDTO> optimizedChunks,
            int promptTokens,
            long compositionTimeMs
    ) {}
}
