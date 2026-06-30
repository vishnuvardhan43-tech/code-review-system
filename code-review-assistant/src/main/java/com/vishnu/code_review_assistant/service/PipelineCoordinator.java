package com.vishnu.code_review_assistant.service;

import com.vishnu.code_review_assistant.ai.TokenBudgetService;
import com.vishnu.code_review_assistant.ai.chunking.ChunkPrioritizationService;
import com.vishnu.code_review_assistant.ai.chunking.ChunkRankingService;
import com.vishnu.code_review_assistant.ai.chunking.SemanticChunkingService;
import com.vishnu.code_review_assistant.ai.enrichment.AIReviewEnrichmentService;
import com.vishnu.code_review_assistant.config.OllamaProperties;
import com.vishnu.code_review_assistant.dto.AIReviewOutput;
import com.vishnu.code_review_assistant.dto.CodeChangeDTO;
import com.vishnu.code_review_assistant.dto.GithubWebhookPayloadDTO;
import com.vishnu.code_review_assistant.dto.OllamaResponseDTO;
import com.vishnu.code_review_assistant.dto.ai.RankedChunkDTO;
import com.vishnu.code_review_assistant.dto.ai.SemanticChunkDTO;
import com.vishnu.code_review_assistant.entity.CodeReviewTask;
import com.vishnu.code_review_assistant.entity.ReviewHistory;
import com.vishnu.code_review_assistant.entity.ReviewStatus;
import com.vishnu.code_review_assistant.dto.github.GitHubReviewThreadDTO;
import com.vishnu.code_review_assistant.github.GitHubReviewBatchPublisher;
import com.vishnu.code_review_assistant.github.IncrementalReviewService;
import com.vishnu.code_review_assistant.github.ReviewThreadService;
import com.vishnu.code_review_assistant.github.SyncContext;
import com.vishnu.code_review_assistant.repository.CodeReviewTaskRepository;
import com.vishnu.code_review_assistant.repository.ReviewHistoryRepository;
import com.vishnu.code_review_assistant.util.TaskStatusTransitionValidator;
import com.vishnu.code_review_assistant.vector.VectorMemoryService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

@Slf4j
@Component
public class PipelineCoordinator {

    private final DiffExtractionService diffExtractionService;
    private final AIAnalysisService aiAnalysisService;
    private final ReviewGenerationService reviewGenerationService;
    private final GitHubPublishingService gitHubPublishingService;
    private final VectorMemoryService vectorMemoryService;
    private final IncrementalReviewService incrementalReviewService;
    private final ReviewThreadService reviewThreadService;
    private final GitHubReviewBatchPublisher reviewBatchPublisher;
    private final SemanticChunkingService semanticChunkingService;
    private final ChunkRankingService chunkRankingService;
    private final ChunkPrioritizationService chunkPrioritizationService;
    private final TokenBudgetService tokenBudgetService;
    private final CodeReviewTaskRepository taskRepository;
    private final ReviewHistoryRepository reviewHistoryRepository;
    private final TaskStatusTransitionValidator statusValidator;
    private final AIReviewEnrichmentService aiReviewEnrichmentService;
    private final OllamaProperties ollamaProperties;

    public PipelineCoordinator(DiffExtractionService diffExtractionService,
                                AIAnalysisService aiAnalysisService,
                                ReviewGenerationService reviewGenerationService,
                                GitHubPublishingService gitHubPublishingService,
                                VectorMemoryService vectorMemoryService,
                                IncrementalReviewService incrementalReviewService,
                                ReviewThreadService reviewThreadService,
                                GitHubReviewBatchPublisher reviewBatchPublisher,
                                SemanticChunkingService semanticChunkingService,
                                ChunkRankingService chunkRankingService,
                                ChunkPrioritizationService chunkPrioritizationService,
                                TokenBudgetService tokenBudgetService,
                                CodeReviewTaskRepository taskRepository,
                                ReviewHistoryRepository reviewHistoryRepository,
                                TaskStatusTransitionValidator statusValidator,
                                AIReviewEnrichmentService aiReviewEnrichmentService,
                                OllamaProperties ollamaProperties) {
        this.diffExtractionService = diffExtractionService;
        this.aiAnalysisService = aiAnalysisService;
        this.reviewGenerationService = reviewGenerationService;
        this.gitHubPublishingService = gitHubPublishingService;
        this.vectorMemoryService = vectorMemoryService;
        this.incrementalReviewService = incrementalReviewService;
        this.reviewThreadService = reviewThreadService;
        this.reviewBatchPublisher = reviewBatchPublisher;
        this.semanticChunkingService = semanticChunkingService;
        this.chunkRankingService = chunkRankingService;
        this.chunkPrioritizationService = chunkPrioritizationService;
        this.tokenBudgetService = tokenBudgetService;
        this.taskRepository = taskRepository;
        this.reviewHistoryRepository = reviewHistoryRepository;
        this.statusValidator = statusValidator;
        this.aiReviewEnrichmentService = aiReviewEnrichmentService;
        this.ollamaProperties = ollamaProperties;
    }

    public CompletableFuture<Void> execute(String taskId,
                                            GithubWebhookPayloadDTO webhook,
                                            SyncContext syncContext,
                                            String correlationId) {
        log.info("[{}] Pipeline execution started - TaskId: {}, Incremental: {}",
                correlationId, taskId,
                syncContext != null && !syncContext.isFullReview());

        return updateStatus(taskId, ReviewStatus.PROCESSING, correlationId)
                .thenCompose(v -> stageExtractDiff(taskId, webhook, syncContext, correlationId))
                .thenCompose(changes -> stageChunk(taskId, changes, webhook, syncContext, correlationId))
                .thenCompose(ctx -> stageAnalyze(taskId, ctx, webhook, correlationId))
                .thenCompose(analysisResult -> stageParseAndEnrich(taskId, analysisResult, webhook, correlationId))
                .thenCompose(review -> stagePublish(taskId, review, webhook, correlationId))
                .thenCompose(v -> stageStoreVector(taskId, webhook, correlationId))
                .thenCompose(v -> stageComplete(taskId, correlationId))
                .exceptionally(error -> handlePipelineError(taskId, correlationId, error));
    }

    public CompletableFuture<Void> execute(String taskId,
                                            GithubWebhookPayloadDTO webhook,
                                            String correlationId) {
        return execute(taskId, webhook, null, correlationId);
    }

    private record ChunkPipelineContext(List<CodeChangeDTO> changes, List<SemanticChunkDTO> chunks,
                                         List<RankedChunkDTO> rankedChunks, SyncContext syncContext) {}

    private record AnalysisResult(String rawResponse, ChunkPipelineContext ctx,
                                   String modelName, Integer tokensUsed, Long analysisTimeMs) {}

    private CompletableFuture<List<CodeChangeDTO>> stageExtractDiff(
            String taskId, GithubWebhookPayloadDTO webhook,
            SyncContext syncContext, String correlationId) {
        log.info("[{}] Stage: DIFF_EXTRACTION - TaskId: {}", correlationId, taskId);

        return diffExtractionService.extractDiff(webhook, syncContext, correlationId)
                .thenApply(changes -> {
                    List<CodeChangeDTO> filtered = incrementalReviewService
                            .filterChanges(changes, syncContext, correlationId);
                    taskRepository.findById(taskId).ifPresent(task -> {
                        task.setCodeDiff(buildDiffPreview(filtered));
                        taskRepository.save(task);
                    });
                    log.info("[{}] Stage complete: DIFF_EXTRACTION - Files: {}", correlationId, filtered.size());
                    return filtered;
                });
    }

    private CompletableFuture<ChunkPipelineContext> stageChunk(
            String taskId, List<CodeChangeDTO> changes,
            GithubWebhookPayloadDTO webhook, SyncContext syncContext,
            String correlationId) {
        log.info("[{}] Stage: SEMANTIC_CHUNKING - TaskId: {}", correlationId, taskId);

        return CompletableFuture.supplyAsync(() -> {
            String repository = webhook.getRepository().getFullName();

            List<SemanticChunkDTO> rawChunks = semanticChunkingService
                    .chunkChanges(changes, repository, correlationId);

            String modelName = "deepseek-coder:6.7b";
            int tokenBudget = tokenBudgetService.calculateBudget(
                    syncContext != null && !syncContext.isFullReview()
                            ? com.vishnu.code_review_assistant.github.RoutingDecision.INCREMENTAL
                            : com.vishnu.code_review_assistant.github.RoutingDecision.FULL_REVIEW,
                    modelName);

            List<RankedChunkDTO> rankedChunks = chunkRankingService
                    .rankChunks(rawChunks, correlationId);

            List<SemanticChunkDTO> selectedChunks = chunkPrioritizationService
                    .prioritize(rankedChunks, tokenBudget, correlationId);

            log.info("[{}] Stage complete: SEMANTIC_CHUNKING - Raw: {}, Ranked: {}, Selected: {}",
                    correlationId, rawChunks.size(), rankedChunks.size(), selectedChunks.size());

            return new ChunkPipelineContext(changes, selectedChunks, rankedChunks, syncContext);
        });
    }

    private CompletableFuture<AnalysisResult> stageAnalyze(
            String taskId, ChunkPipelineContext ctx,
            GithubWebhookPayloadDTO webhook, String correlationId) {
        log.info("[{}] Stage: AI_ANALYSIS - TaskId: {}", correlationId, taskId);
        long startTime = System.currentTimeMillis();

        return updateStatus(taskId, ReviewStatus.AI_ANALYZING, correlationId)
                .thenCompose(v -> aiAnalysisService.analyze(
                        taskId, ctx.changes(), ctx.chunks(), ctx.rankedChunks(),
                        webhook.getRepository().getFullName(),
                        webhook.getPullRequest().getNumber(),
                        webhook.getPullRequest().getHead().getRef(),
                        ctx.syncContext(),
                        correlationId))
                .thenApply(response -> {
                    long analysisTimeMs = System.currentTimeMillis() - startTime;
                    String modelName = response.getModel() != null ? response.getModel() : ollamaProperties.getModel();
                    Integer tokensUsed = response.getEvalCount();

                    taskRepository.findById(taskId).ifPresent(task -> {
                        task.setModelUsed(modelName);
                        task.setTokensUsed(tokensUsed);
                        task.setAnalysisTimeMs(analysisTimeMs);
                        taskRepository.save(task);
                    });

                    return new AnalysisResult(response.getResponse(), ctx, modelName, tokensUsed, analysisTimeMs);
                });
    }

    private CompletableFuture<AIReviewOutput> stageParseAndEnrich(
            String taskId, AnalysisResult analysisResult,
            GithubWebhookPayloadDTO webhook, String correlationId) {
        log.info("[{}] Stage: REVIEW_GENERATION - TaskId: {}", correlationId, taskId);

        return updateStatus(taskId, ReviewStatus.GENERATING_REVIEW, correlationId)
                .thenCompose(v -> CompletableFuture.supplyAsync(() -> {
                    String rawResponse = analysisResult.rawResponse();
                    AIReviewOutput review = reviewGenerationService.parseAndValidate(rawResponse, correlationId);

                    if (review.isValid() || review.hasIssues()) {
                        String language = resolveLanguage(analysisResult.ctx().rankedChunks());
                        aiReviewEnrichmentService.enrich(review, analysisResult.ctx().changes(),
                                language, correlationId);

                        String formattedComment = reviewGenerationService.formatReviewComment(review, correlationId);
                        taskRepository.findById(taskId).ifPresent(task -> {
                            task.setAiReviewContent(formattedComment);
                            taskRepository.save(task);
                        });
                    }

                    return review;
                }));
    }

    private String resolveLanguage(List<RankedChunkDTO> rankedChunks) {
        if (rankedChunks == null || rankedChunks.isEmpty()) return null;
        return rankedChunks.get(0).getChunk() != null
                ? rankedChunks.get(0).getChunk().getLanguage() : null;
    }

    private CompletableFuture<AIReviewOutput> stagePublish(
            String taskId, AIReviewOutput review,
            GithubWebhookPayloadDTO webhook, String correlationId) {
        log.info("[{}] Stage: GITHUB_PUBLISH - TaskId: {}", correlationId, taskId);

        return updateStatus(taskId, ReviewStatus.POSTING_TO_GITHUB, correlationId)
                .thenCompose(v -> publishInlineReview(taskId, review, webhook, correlationId))
                .thenApply(reviewId -> {
                    taskRepository.findById(taskId).ifPresent(task -> {
                        task.setGithubReviewId(reviewId);
                        taskRepository.save(task);
                    });
                    log.info("[{}] Stage complete: GITHUB_PUBLISH - ReviewId: {}", correlationId, reviewId);
                    return review;
                });
    }

    private CompletableFuture<Long> publishInlineReview(String taskId, AIReviewOutput review,
                                                         GithubWebhookPayloadDTO webhook,
                                                         String correlationId) {
        String comment = taskRepository.findById(taskId)
                .map(CodeReviewTask::getAiReviewContent)
                .orElse("");

        final String summaryBody = comment.isBlank()
                ? reviewGenerationService.formatReviewComment(review, correlationId)
                : comment;

        var task = taskRepository.findById(taskId).orElse(null);
        String headSha = task != null ? task.getHeadSha() : null;

        if (!review.hasIssues() || headSha == null) {
            log.info("[{}] No inline comments or no head SHA — publishing summary only", correlationId);
            return gitHubPublishingService.publishReview(webhook, summaryBody, correlationId);
        }

        List<GitHubReviewThreadDTO> inlineComments = reviewThreadService
                .organizeInlineComments(review, correlationId);

        if (inlineComments.isEmpty()) {
            log.info("[{}] No mappable inline comments — publishing summary", correlationId);
            return gitHubPublishingService.publishReview(webhook, summaryBody, correlationId);
        }

        log.info("[{}] Publishing inline review - Comments: {}, HeadSHA: {}",
                correlationId, inlineComments.size(), headSha);

        return reviewBatchPublisher.publishReview(webhook, headSha, summaryBody, inlineComments, correlationId)
                .exceptionally(error -> {
                    log.warn("[{}] Inline review failed, falling back to summary: {}",
                            correlationId, error.getMessage());
                    return gitHubPublishingService.publishReview(webhook, summaryBody, correlationId).join();
                });
    }

    private CompletableFuture<Void> stageStoreVector(
            String taskId, GithubWebhookPayloadDTO webhook, String correlationId) {
        log.info("[{}] Stage: VECTOR_STORE - TaskId: {}", correlationId, taskId);

        return taskRepository.findById(taskId)
                .map(task -> {
                    String content = task.getAiReviewContent();
                    if (content != null && !content.isBlank()) {
                        return vectorMemoryService.storeReviewVector(taskId, content, correlationId);
                    }
                    return CompletableFuture.<Void>completedFuture(null);
                })
                .orElse(CompletableFuture.completedFuture(null));
    }

    private CompletableFuture<Void> stageComplete(String taskId, String correlationId) {
        return updateStatus(taskId, ReviewStatus.COMPLETED, correlationId)
                .thenRun(() -> {
                    persistReviewHistory(taskId, correlationId);
                    log.info("[{}] Pipeline execution completed - TaskId: {}", correlationId, taskId);
                });
    }

    private Void handlePipelineError(String taskId, String correlationId, Throwable error) {
        log.error("[{}] Pipeline execution failed - TaskId: {}, Error: {}",
                correlationId, taskId, error.getMessage() != null ? error.getMessage() : error.getClass().getSimpleName());
        log.error("[{}] Pipeline exception stack trace:", correlationId, error);

        taskRepository.findById(taskId).ifPresent(task -> {
            task.setStatus(ReviewStatus.FAILED);
            task.setErrorMessage(error.getMessage() != null ? truncate(error.getMessage(), 500) : "Unknown pipeline error");
            task.setCompletedAt(LocalDateTime.now());
            taskRepository.save(task);
        });

        persistReviewHistory(taskId, correlationId);
        return null;
    }

    private CompletableFuture<Void> updateStatus(String taskId, ReviewStatus newStatus, String correlationId) {
        taskRepository.findById(taskId).ifPresent(task -> {
            statusValidator.validateTransition(task.getStatus(), newStatus, taskId);
            task.setStatus(newStatus);
            if (newStatus == ReviewStatus.COMPLETED || newStatus == ReviewStatus.FAILED) {
                task.setCompletedAt(LocalDateTime.now());
            }
            taskRepository.save(task);
            log.debug("[{}] Task status updated: {} -> {} (TaskId: {})",
                    correlationId, task.getStatus(), newStatus, taskId);
        });
        return CompletableFuture.completedFuture(null);
    }

    private void persistReviewHistory(String taskId, String correlationId) {
        try {
            taskRepository.findById(taskId).ifPresent(task -> {
                ReviewHistory history = ReviewHistory.builder()
                        .id(UUID.randomUUID().toString())
                        .codeReviewTaskId(taskId)
                        .modelUsed(task.getModelUsed() != null ? task.getModelUsed() : "unknown")
                        .tokensUsed(task.getTokensUsed())
                        .analysisTimeMs(task.getAnalysisTimeMs() != null ? task.getAnalysisTimeMs().intValue() : null)
                        .createdAt(LocalDateTime.now())
                        .build();
                reviewHistoryRepository.save(history);
            });
        } catch (Exception e) {
            log.warn("[{}] Failed to persist review history - TaskId: {}", correlationId, taskId, e);
        }
    }

    private String buildDiffPreview(List<CodeChangeDTO> changes) {
        StringBuilder sb = new StringBuilder();
        for (CodeChangeDTO change : changes) {
            sb.append(change.getFilePath()).append(" | ")
                    .append(change.getAdditions()).append("+ ")
                    .append(change.getDeletions()).append("-\n");
        }
        return sb.toString();
    }

    private String truncate(String value, int maxLength) {
        if (value.length() <= maxLength) return value;
        return value.substring(0, maxLength) + "...";
    }
}
