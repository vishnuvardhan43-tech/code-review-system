package com.vishnu.code_review_assistant.ai.prompt;

import com.vishnu.code_review_assistant.dto.ai.PromptSelectionResultDTO;
import com.vishnu.code_review_assistant.dto.ai.RankedChunkDTO;
import com.vishnu.code_review_assistant.dto.ai.SemanticChunkDTO;
import com.vishnu.code_review_assistant.github.RepositoryContext;
import com.vishnu.code_review_assistant.github.RepositoryContextService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Set;

@Slf4j
@Component
public class PromptSelectionEngine {

    private static final Set<String> SECURITY_LANGUAGES = Set.of("java", "javascript", "typescript", "rust");
    private static final Set<String> PERFORMANCE_LANGUAGES = Set.of("go", "rust", "c++", "java");

    private static final double MODERATE_PRESSURE_THRESHOLD = 0.75;
    private static final double AGGRESSIVE_PRESSURE_THRESHOLD = 1.0;

    private final RepositoryContextService repositoryContextService;

    public PromptSelectionEngine(RepositoryContextService repositoryContextService) {
        this.repositoryContextService = repositoryContextService;
    }

    public PromptSelectionResultDTO select(ReviewStrategy strategy,
                                            List<RankedChunkDTO> rankedChunks,
                                            String repository,
                                            int tokenBudget,
                                            String correlationId) {
        RepositoryContext repoContext = repositoryContextService.getContext(repository);
        String detectedLanguage = resolvePrimaryLanguage(repoContext, rankedChunks);

        boolean hasSecurityChunks = hasSecurityRelevant(rankedChunks);
        boolean hasPerformanceChunks = hasPerformanceRelevant(rankedChunks);
        int totalChunks = rankedChunks != null ? rankedChunks.size() : 0;
        int estimatedTokenDemand = estimateTokenDemand(rankedChunks);

        PromptSelectionResultDTO.CompressionLevel compressionLevel = resolveCompressionLevel(
                estimatedTokenDemand, tokenBudget, strategy);

        String systemPromptVariant = resolveSystemPromptVariant(strategy, detectedLanguage);
        String languageSpecialization = resolveLanguageSpecialization(detectedLanguage, strategy);

        PromptSelectionResultDTO result = PromptSelectionResultDTO.builder()
                .strategy(strategy)
                .systemPromptVariant(systemPromptVariant)
                .languageSpecialization(languageSpecialization)
                .compressionLevel(compressionLevel)
                .detectedLanguage(detectedLanguage)
                .hasSecurityChunks(hasSecurityChunks)
                .hasPerformanceChunks(hasPerformanceChunks)
                .totalChunks(totalChunks)
                .estimatedTokenDemand(estimatedTokenDemand)
                .tokenBudget(tokenBudget)
                .build();

        log.info("[{}] Prompt selection complete - strategy={}, system={}, lang={}, compression={}, "
                        + "demand={}, budget={}, ratio={:.2f}",
                correlationId, strategy, systemPromptVariant, languageSpecialization,
                compressionLevel, estimatedTokenDemand, tokenBudget,
                result.getTokenPressureRatio());

        return result;
    }

    private String resolveSystemPromptVariant(ReviewStrategy strategy, String language) {
        return switch (strategy) {
            case SECURITY_FOCUSED -> "code-review-security";
            case PERFORMANCE_FOCUSED -> "code-review-performance";
            case MAINTAINABILITY_FOCUSED -> "code-review-maintainability";
            case ARCHITECTURE_FOCUSED -> "code-review-architecture";
            case QUICK_REVIEW -> "code-review-quick";
            case FULL_REVIEW -> "code-review";
        };
    }

    private String resolveLanguageSpecialization(String language, ReviewStrategy strategy) {
        if (language == null) return null;

        String lang = language.toLowerCase();
        if (strategy == ReviewStrategy.QUICK_REVIEW) return null;

        return switch (lang) {
            case "java" -> "lang-java";
            case "python" -> "lang-python";
            case "javascript" -> "lang-javascript";
            case "typescript" -> "lang-typescript";
            case "go" -> "lang-go";
            case "rust" -> "lang-rust";
            default -> null;
        };
    }

    private PromptSelectionResultDTO.CompressionLevel resolveCompressionLevel(
            int tokenDemand, int tokenBudget, ReviewStrategy strategy) {
        if (tokenBudget <= 0 || tokenDemand <= 0) {
            return PromptSelectionResultDTO.CompressionLevel.NONE;
        }

        double ratio = (double) tokenDemand / tokenBudget;

        if (strategy == ReviewStrategy.QUICK_REVIEW && ratio > 0.5) {
            return PromptSelectionResultDTO.CompressionLevel.AGGRESSIVE;
        }

        if (ratio >= AGGRESSIVE_PRESSURE_THRESHOLD) {
            return PromptSelectionResultDTO.CompressionLevel.AGGRESSIVE;
        }

        if (ratio >= MODERATE_PRESSURE_THRESHOLD) {
            return PromptSelectionResultDTO.CompressionLevel.MODERATE;
        }

        return PromptSelectionResultDTO.CompressionLevel.NONE;
    }

    private String resolvePrimaryLanguage(RepositoryContext repoContext, List<RankedChunkDTO> rankedChunks) {
        if (repoContext.getPrimaryLanguage() != null) {
            return repoContext.getPrimaryLanguage();
        }

        if (rankedChunks != null && !rankedChunks.isEmpty()) {
            return rankedChunks.get(0).getChunk().getLanguage();
        }

        return null;
    }

    private boolean hasSecurityRelevant(List<RankedChunkDTO> rankedChunks) {
        if (rankedChunks == null) return false;
        return rankedChunks.stream().anyMatch(RankedChunkDTO::isSecurityRelevant);
    }

    private boolean hasPerformanceRelevant(List<RankedChunkDTO> rankedChunks) {
        if (rankedChunks == null) return false;
        return rankedChunks.stream()
                .anyMatch(r -> r.getChunk() != null
                        && r.getChunk().getChunkType().equals("METHOD")
                        && r.getRelevanceScore() > 0.6);
    }

    private int estimateTokenDemand(List<RankedChunkDTO> rankedChunks) {
        if (rankedChunks == null) return 0;
        return rankedChunks.stream()
                .mapToInt(r -> r.getChunk() != null ? r.getChunk().getEstimatedTokens() : 0)
                .sum();
    }
}
