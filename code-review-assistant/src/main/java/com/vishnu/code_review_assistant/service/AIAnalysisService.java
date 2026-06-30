package com.vishnu.code_review_assistant.service;

import com.vishnu.code_review_assistant.ai.TokenBudgetService;
import com.vishnu.code_review_assistant.ai.model.ModelRouterService;
import com.vishnu.code_review_assistant.ai.prompt.AdaptivePromptService;
import com.vishnu.code_review_assistant.ai.prompt.ReviewStrategy;
import com.vishnu.code_review_assistant.ai.prompt.ReviewStrategyEngine;
import com.vishnu.code_review_assistant.ai.retrieval.GroundingValidationService;
import com.vishnu.code_review_assistant.ai.retrieval.SemanticRetrievalService;
import com.vishnu.code_review_assistant.ai.validation.AIValidationService;
import com.vishnu.code_review_assistant.ai.validation.ReliabilityAssessmentService;
import com.vishnu.code_review_assistant.client.OllamaClient;
import com.vishnu.code_review_assistant.dto.AIReviewOutput;
import com.vishnu.code_review_assistant.dto.CodeChangeDTO;
import com.vishnu.code_review_assistant.dto.OllamaResponseDTO;
import com.vishnu.code_review_assistant.dto.ai.RankedChunkDTO;
import com.vishnu.code_review_assistant.dto.ai.ReviewReliabilityDTO;
import com.vishnu.code_review_assistant.dto.ai.SemanticChunkDTO;
import com.vishnu.code_review_assistant.github.RoutingDecision;
import com.vishnu.code_review_assistant.github.SyncContext;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.concurrent.CompletableFuture;

@Slf4j
@Service
public class AIAnalysisService {

    private final AdaptivePromptService adaptivePromptService;
    private final SemanticRetrievalService semanticRetrievalService;
    private final GroundingValidationService groundingValidationService;
    private final ReviewStrategyEngine reviewStrategyEngine;
    private final AIValidationService aiValidationService;
    private final ReliabilityAssessmentService reliabilityAssessmentService;
    private final OllamaClient ollamaClient;
    private final ModelRouterService modelRouterService;
    private final TokenBudgetService tokenBudgetService;
    private final ReviewGenerationService reviewGenerationService;

    public AIAnalysisService(AdaptivePromptService adaptivePromptService,
                              SemanticRetrievalService semanticRetrievalService,
                              GroundingValidationService groundingValidationService,
                              ReviewStrategyEngine reviewStrategyEngine,
                              AIValidationService aiValidationService,
                              ReliabilityAssessmentService reliabilityAssessmentService,
                              OllamaClient ollamaClient,
                              ModelRouterService modelRouterService,
                              TokenBudgetService tokenBudgetService,
                              ReviewGenerationService reviewGenerationService) {
        this.adaptivePromptService = adaptivePromptService;
        this.semanticRetrievalService = semanticRetrievalService;
        this.groundingValidationService = groundingValidationService;
        this.reviewStrategyEngine = reviewStrategyEngine;
        this.aiValidationService = aiValidationService;
        this.reliabilityAssessmentService = reliabilityAssessmentService;
        this.ollamaClient = ollamaClient;
        this.modelRouterService = modelRouterService;
        this.tokenBudgetService = tokenBudgetService;
        this.reviewGenerationService = reviewGenerationService;
    }

    public CompletableFuture<OllamaResponseDTO> analyze(String taskId,
                                              List<CodeChangeDTO> changes,
                                              String repository,
                                              Integer prNumber,
                                              String branch,
                                              String correlationId) {
        return analyze(taskId, changes, null, null, repository, prNumber, branch, null, correlationId);
    }

    public CompletableFuture<OllamaResponseDTO> analyze(String taskId,
                                              List<CodeChangeDTO> changes,
                                              String repository,
                                              Integer prNumber,
                                              String branch,
                                              List<SemanticChunkDTO> chunks,
                                              String correlationId) {
        return analyze(taskId, changes, chunks, null, repository, prNumber, branch, null, correlationId);
    }

    public CompletableFuture<OllamaResponseDTO> analyze(String taskId,
                                              List<CodeChangeDTO> changes,
                                              List<SemanticChunkDTO> chunks,
                                              List<RankedChunkDTO> rankedChunks,
                                              String repository,
                                              Integer prNumber,
                                              String branch,
                                              SyncContext syncContext,
                                              String correlationId) {
        long startTime = System.currentTimeMillis();

        String diffText = buildDiffText(changes);
        String modelName = modelRouterService.resolveReviewModel();
        RoutingDecision routingDecision = syncContext != null && !syncContext.isFullReview()
                ? RoutingDecision.INCREMENTAL : RoutingDecision.FULL_REVIEW;
        int tokenBudget = tokenBudgetService.calculateBudget(routingDecision, modelName);

        ReviewStrategy strategy = reviewStrategyEngine.select(
                changes, rankedChunks, repository, syncContext, correlationId);

        String detectedLanguage = resolveDetectedLanguage(rankedChunks);

        CompletableFuture<SemanticRetrievalService.RetrievalPipelineResult> retrievalFuture =
                semanticRetrievalService.retrieve(
                        diffText, strategy, rankedChunks, repository,
                        detectedLanguage, syncContext, correlationId);

        return retrievalFuture.thenCompose(retrievalResult -> {
            List<String> similarPatterns = retrievalResult.toSimilarPatterns();

            log.info("[{}] Retrieval pipeline - Results: {}, Patterns: {}, Suppressed: {}, "
                            + "CompressedTokens: {}, Duration: {}ms",
                    correlationId, retrievalResult.finalCount(),
                    retrievalResult.patterns().size(),
                    retrievalResult.suppressedDuplicates(),
                    retrievalResult.compressedTokens(),
                    retrievalResult.durationMs());

            AdaptivePromptService.AdaptivePromptResult promptResult =
                    adaptivePromptService.compose(
                            taskId, changes, chunks, rankedChunks,
                            repository, syncContext, similarPatterns,
                            tokenBudget, correlationId);

            log.info("[{}] Adaptive prompt composed - strategy={}, layers={}, "
                            + "compression={}/{}, promptTokens={}, compositionTime={}ms",
                    correlationId, promptResult.strategy(),
                    promptResult.route().getTotalLayers(),
                    promptResult.compression().getOriginalTokens(),
                    promptResult.compression().getCompressedTokens(),
                    promptResult.promptTokens(),
                    promptResult.compositionTimeMs());

            if (log.isTraceEnabled()) {
                log.trace("[{}] Full adaptive prompt:\n{}", correlationId, promptResult.prompt());
            }

            return ollamaClient.generateReview(promptResult.prompt(), correlationId)
                    .thenApply(response -> {
                        String rawResponse = response.getResponse();

                        runFullValidation(rawResponse, retrievalResult, rankedChunks,
                                correlationId);

                        log.info("[{}] AI analysis complete - Duration={}ms, TokensOut={}, "
                                        + "Strategy={}, Route={}, Compression={}, "
                                        + "RetrievalResults={}",
                                correlationId, System.currentTimeMillis() - startTime,
                                response.getEvalCount() != null ? response.getEvalCount() : "unknown",
                                promptResult.strategy(),
                                promptResult.route().getLayerSummary(),
                                promptResult.compression().getSummary(),
                                retrievalResult.finalCount());

                        return response;
                    });
        });
    }

    private void runFullValidation(String rawResponse,
                                    SemanticRetrievalService.RetrievalPipelineResult retrievalResult,
                                    List<RankedChunkDTO> rankedChunks,
                                    String correlationId) {
        try {
            AIReviewOutput review = reviewGenerationService.parseRawResponse(rawResponse);
            if (review == null) {
                log.debug("[{}] Validation skipped - failed to parse review", correlationId);
                return;
            }

            GroundingValidationService.GroundingResult grounding =
                    groundingValidationService.validate(
                            review, retrievalResult.retrievals(), correlationId);

            List<String> availableFiles = extractFiles(review);

            AIValidationService.AIReviewValidationResult validationResult =
                    aiValidationService.validate(
                            review, grounding.validations(),
                            retrievalResult.retrievals(), rankedChunks,
                            availableFiles, correlationId);

            List<Double> confidenceScores = validationResult.validationResults().stream()
                    .map(r -> r.getConfidence() != null ? r.getConfidence().getOverallScore() : 0.5)
                    .toList();

            ReviewReliabilityDTO reliability =
                    reliabilityAssessmentService.assess(validationResult, confidenceScores, correlationId);

            log.info("[{}] Full validation - Grounding: {:.2f} support, Validation: {} suppressed, "
                            + "{} downgrades, Reliability: {} ({:.2f})",
                    correlationId, grounding.supportRatio(),
                    validationResult.suppressedCount(),
                    validationResult.severityDowngrades(),
                    reliability.getReliabilityLevel(),
                    reliability.getOverallReliability());
        } catch (Exception e) {
            log.warn("[{}] Validation pipeline failed (non-fatal): {}", correlationId, e.getMessage());
        }
    }

    private List<String> extractFiles(AIReviewOutput review) {
        if (review == null || review.getIssues() == null) return List.of();
        return review.getIssues().stream()
                .map(AIReviewOutput.ReviewIssue::getFile)
                .filter(f -> f != null && !f.isBlank())
                .distinct()
                .toList();
    }

    private String buildDiffText(List<CodeChangeDTO> changes) {
        if (changes.isEmpty()) return "";

        StringBuilder sb = new StringBuilder();
        for (CodeChangeDTO change : changes) {
            if (change.getDiffContent() != null && !change.getDiffContent().isEmpty()) {
                sb.append("--- ").append(change.getFilePath()).append("\n");
                sb.append("+++ ").append(change.getFilePath()).append("\n");
                sb.append(change.getDiffContent()).append("\n\n");
            }
        }
        return sb.toString();
    }

    private String resolveDetectedLanguage(List<RankedChunkDTO> rankedChunks) {
        if (rankedChunks == null || rankedChunks.isEmpty()) return null;
        return rankedChunks.get(0).getChunk() != null
                ? rankedChunks.get(0).getChunk().getLanguage() : null;
    }
}
