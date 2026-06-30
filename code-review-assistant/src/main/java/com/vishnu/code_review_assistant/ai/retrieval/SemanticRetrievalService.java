package com.vishnu.code_review_assistant.ai.retrieval;

import com.vishnu.code_review_assistant.ai.embedding.EmbeddingProvider;
import com.vishnu.code_review_assistant.ai.prompt.ReviewStrategy;
import com.vishnu.code_review_assistant.client.QdrantClient;
import com.vishnu.code_review_assistant.config.QdrantProperties;
import com.vishnu.code_review_assistant.dto.ai.RankedChunkDTO;
import com.vishnu.code_review_assistant.dto.ai.RankedRetrievalDTO;
import com.vishnu.code_review_assistant.dto.ai.RetrievalResultDTO;
import com.vishnu.code_review_assistant.dto.ai.SimilarIssueDTO;
import com.vishnu.code_review_assistant.github.SyncContext;
import com.vishnu.code_review_assistant.vector.RepositoryMemoryService;
import com.vishnu.code_review_assistant.vector.VectorMemoryService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.concurrent.CompletableFuture;

@Slf4j
@Service
public class SemanticRetrievalService {

    private final EmbeddingProvider embeddingProvider;
    private final QdrantClient qdrantClient;
    private final QdrantProperties qdrantProperties;
    private final RetrievalQueryBuilder queryBuilder;
    private final RepositoryMemoryService repositoryMemoryService;
    private final RetrievalRankingService rankingService;
    private final SimilarIssueDetectionService similarIssueDetectionService;
    private final RetrievalCompressionService compressionService;
    private final VectorMemoryService vectorMemoryService;

    public SemanticRetrievalService(EmbeddingProvider embeddingProvider,
                                     QdrantClient qdrantClient,
                                     QdrantProperties qdrantProperties,
                                     RetrievalQueryBuilder queryBuilder,
                                     RepositoryMemoryService repositoryMemoryService,
                                     RetrievalRankingService rankingService,
                                     SimilarIssueDetectionService similarIssueDetectionService,
                                     RetrievalCompressionService compressionService,
                                     VectorMemoryService vectorMemoryService) {
        this.embeddingProvider = embeddingProvider;
        this.qdrantClient = qdrantClient;
        this.qdrantProperties = qdrantProperties;
        this.queryBuilder = queryBuilder;
        this.repositoryMemoryService = repositoryMemoryService;
        this.rankingService = rankingService;
        this.similarIssueDetectionService = similarIssueDetectionService;
        this.compressionService = compressionService;
        this.vectorMemoryService = vectorMemoryService;
    }

    public CompletableFuture<RetrievalPipelineResult> retrieve(String baseContext,
                                                                 ReviewStrategy strategy,
                                                                 List<RankedChunkDTO> rankedChunks,
                                                                 String repository,
                                                                 String language,
                                                                 SyncContext syncContext,
                                                                 String correlationId) {
        long startTime = System.currentTimeMillis();

        if (!embeddingProvider.isAvailable() || !qdrantProperties.isEnabled()) {
            log.debug("[{}] Semantic retrieval skipped - provider unavailable or disabled", correlationId);
            return CompletableFuture.completedFuture(emptyResult());
        }

        String expandedQuery = queryBuilder.buildQuery(
                baseContext, strategy, rankedChunks, repository, correlationId);

        return embeddingProvider.generateEmbedding(expandedQuery, correlationId)
                .thenCompose(vector -> {
                    log.debug("[{}] Strategy-aware embedding generated, searching Qdrant - "
                                    + "Strategy: {}, QueryLength: {}, Dimensions: {}",
                            correlationId, strategy, expandedQuery.length(), vector.size());
                    return qdrantClient.searchSimilar(vector,
                            qdrantProperties.getSimilaritySearchLimit(), correlationId);
                })
                .thenApply(rawResults -> {
                    List<RetrievalResultDTO> results = convertResults(rawResults, repository);

                    results = repositoryMemoryService.filterByRepository(
                            results, repository, correlationId);
                    results = repositoryMemoryService.enrichWithRepoContext(
                            results, repository, correlationId);

                    repositoryMemoryService.recordRetrievalHit(repository);

                    List<RankedRetrievalDTO> ranked = rankingService.rank(
                            results, repository, strategy.name(), language, correlationId);

                    SimilarIssueDetectionService.DedupResult dedupResult =
                            similarIssueDetectionService.deduplicate(ranked, correlationId);

                    RetrievalCompressionService.CompressionResult compressionResult =
                            compressionService.compress(dedupResult.deduplicated(), correlationId);

                    long totalDuration = System.currentTimeMillis() - startTime;

                    log.info("[{}] Retrieval pipeline complete - QueryLength: {}, Raw: {}, "
                                    + "RepoFiltered: {}, Ranked: {}, DedupSuppressed: {}, "
                                    + "Compressed: {}, Patterns: {}, Duration: {}ms",
                            correlationId, expandedQuery.length(), rawResults.size(),
                            results.size(), ranked.size(), dedupResult.suppressedCount(),
                            compressionResult.retrievals().size(),
                            dedupResult.patterns().size(), totalDuration);

                    return new RetrievalPipelineResult(
                            compressionResult.retrievals(),
                            dedupResult.patterns(),
                            rawResults.size(),
                            compressionResult.retrievals().size(),
                            dedupResult.suppressedCount(),
                            compressionResult.savedTokens(),
                            totalDuration
                    );
                })
                .exceptionally(error -> {
                    log.warn("[{}] Semantic retrieval failed, falling back to basic search: {}",
                            correlationId, error.getMessage());
                    return fallbackRetrieval(baseContext, correlationId);
                });
    }

    private List<RetrievalResultDTO> convertResults(List<QdrantClient.SimilarResult> rawResults,
                                                     String defaultRepository) {
        if (rawResults == null || rawResults.isEmpty()) {
            return List.of();
        }

        return rawResults.stream()
                .map(r -> RetrievalResultDTO.builder()
                        .id(r.getId())
                        .score(r.getScore())
                        .content(r.getPayload() != null ? r.getPayload().toString() : "")
                        .repository(defaultRepository)
                        .timestamp(LocalDateTime.now())
                        .severityDistribution(new HashMap<>())
                        .build())
                .toList();
    }

    private RetrievalPipelineResult emptyResult() {
        return new RetrievalPipelineResult(
                List.of(), List.of(), 0, 0, 0, 0, 0);
    }

    private RetrievalPipelineResult fallbackRetrieval(String baseContext, String correlationId) {
        List<String> basicResults = vectorMemoryService.searchSimilarPatterns(
                baseContext, correlationId).join();

        List<RankedRetrievalDTO> ranked = basicResults.stream()
                .map(r -> {
                    RetrievalResultDTO dto = RetrievalResultDTO.builder()
                            .id("fallback-" + r.hashCode())
                            .score(0.5)
                            .content(r)
                            .timestamp(LocalDateTime.now())
                            .severityDistribution(new HashMap<>())
                            .build();
                    return RankedRetrievalDTO.builder()
                            .retrieval(dto)
                            .relevanceScore(0.5)
                            .similarityScore(0.5)
                            .repoRelevance(0.5)
                            .strategyAlignment(0.5)
                            .recencyWeight(0.5)
                            .severityWeight(0.5)
                            .featureScores(Collections.emptyMap())
                            .build();
                })
                .toList();

        return new RetrievalPipelineResult(
                ranked, List.of(), basicResults.size(), ranked.size(), 0, 0, 0);
    }

    public record RetrievalPipelineResult(
            List<RankedRetrievalDTO> retrievals,
            List<SimilarIssueDTO> patterns,
            int rawCount,
            int finalCount,
            int suppressedDuplicates,
            int compressedTokens,
            long durationMs
    ) {
        public boolean hasRetrievals() {
            return retrievals != null && !retrievals.isEmpty();
        }

        public boolean hasPatterns() {
            return patterns != null && !patterns.isEmpty();
        }

        public List<String> toSimilarPatterns() {
            if (!hasRetrievals()) return List.of();
            return retrievals.stream()
                    .filter(r -> r.getRetrieval() != null && r.getRetrieval().hasContent())
                    .map(r -> "[similarity: " + String.format("%.2f", r.getSimilarityScore())
                            + "][relevance: " + String.format("%.2f", r.getRelevanceScore())
                            + "] " + r.getRetrieval().truncateContent(300))
                    .toList();
        }
    }
}
