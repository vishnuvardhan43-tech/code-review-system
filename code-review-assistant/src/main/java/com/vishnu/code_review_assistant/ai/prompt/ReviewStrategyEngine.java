package com.vishnu.code_review_assistant.ai.prompt;

import com.vishnu.code_review_assistant.dto.CodeChangeDTO;
import com.vishnu.code_review_assistant.dto.ai.RankedChunkDTO;
import com.vishnu.code_review_assistant.dto.ai.SemanticChunkDTO;
import com.vishnu.code_review_assistant.github.RepositoryContext;
import com.vishnu.code_review_assistant.github.RepositoryContextService;
import com.vishnu.code_review_assistant.github.SyncContext;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Set;

@Slf4j
@Component
public class ReviewStrategyEngine {

    private static final Set<String> PERFORMANCE_PATTERNS = Set.of(
            "for", "while", "loop", "query", "fetch", "n+1", "cache",
            "optimize", "batch", "stream", "async", "thread", "pool",
            "lock", "mutex", "semaphore", "buffer", "alloc"
    );

    private static final int LARGE_PR_THRESHOLD = 20;
    private static final int MEDIUM_PR_THRESHOLD = 10;

    private final RepositoryContextService repositoryContextService;

    public ReviewStrategyEngine(RepositoryContextService repositoryContextService) {
        this.repositoryContextService = repositoryContextService;
    }

    public ReviewStrategy select(List<CodeChangeDTO> changes,
                                  List<RankedChunkDTO> rankedChunks,
                                  String repository,
                                  SyncContext syncContext,
                                  String correlationId) {
        boolean isIncremental = syncContext != null && !syncContext.isFullReview();
        int fileCount = changes != null ? changes.size() : 0;
        boolean hasSecurityChunks = hasSecurityRelevantChunks(rankedChunks);
        boolean hasPerformanceRelevance = hasPerformancePatterns(changes);
        RepositoryContext repoContext = repositoryContextService.getContext(repository);

        ReviewStrategy strategy = resolveStrategy(
                isIncremental, fileCount, hasSecurityChunks,
                hasPerformanceRelevance, repoContext, correlationId);

        log.info("[{}] Strategy selected: {} (incremental={}, files={}, security={}, performance={})",
                correlationId, strategy, isIncremental, fileCount,
                hasSecurityChunks, hasPerformanceRelevance);

        return strategy;
    }

    private ReviewStrategy resolveStrategy(boolean isIncremental, int fileCount,
                                            boolean hasSecurityChunks,
                                            boolean hasPerformanceRelevance,
                                            RepositoryContext repoContext,
                                            String correlationId) {
        if (hasSecurityChunks) {
            return ReviewStrategy.SECURITY_FOCUSED;
        }

        if (isIncremental && fileCount <= 3) {
            return ReviewStrategy.QUICK_REVIEW;
        }

        if (hasPerformanceRelevance) {
            return ReviewStrategy.PERFORMANCE_FOCUSED;
        }

        if (fileCount > LARGE_PR_THRESHOLD) {
            return ReviewStrategy.ARCHITECTURE_FOCUSED;
        }

        if (fileCount > MEDIUM_PR_THRESHOLD) {
            return ReviewStrategy.MAINTAINABILITY_FOCUSED;
        }

        if (repoContext.getPrimaryLanguage() != null && isComplexLanguage(repoContext.getPrimaryLanguage())) {
            return ReviewStrategy.MAINTAINABILITY_FOCUSED;
        }

        return ReviewStrategy.FULL_REVIEW;
    }

    private boolean hasSecurityRelevantChunks(List<RankedChunkDTO> rankedChunks) {
        if (rankedChunks == null) return false;
        return rankedChunks.stream().anyMatch(RankedChunkDTO::isSecurityRelevant);
    }

    private boolean hasPerformancePatterns(List<CodeChangeDTO> changes) {
        if (changes == null) return false;
        return changes.stream()
                .filter(c -> c.getDiffContent() != null)
                .anyMatch(c -> {
                    String content = c.getDiffContent().toLowerCase();
                    return PERFORMANCE_PATTERNS.stream().anyMatch(content::contains);
                });
    }

    private boolean isComplexLanguage(String language) {
        return switch (language.toLowerCase()) {
            case "java", "c++", "rust", "scala", "kotlin" -> true;
            default -> false;
        };
    }
}
