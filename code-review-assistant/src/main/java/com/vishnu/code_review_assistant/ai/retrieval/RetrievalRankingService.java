package com.vishnu.code_review_assistant.ai.retrieval;

import com.vishnu.code_review_assistant.dto.ai.RankedRetrievalDTO;
import com.vishnu.code_review_assistant.dto.ai.RetrievalResultDTO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@Service
public class RetrievalRankingService {

    private static final double SIMILARITY_WEIGHT = 0.40;
    private static final double REPO_RELEVANCE_WEIGHT = 0.25;
    private static final double STRATEGY_ALIGNMENT_WEIGHT = 0.20;
    private static final double RECENCY_WEIGHT = 0.10;
    private static final double SEVERITY_WEIGHT = 0.05;

    private final RetrievalScoringService scoringService;

    public RetrievalRankingService(RetrievalScoringService scoringService) {
        this.scoringService = scoringService;
    }

    public List<RankedRetrievalDTO> rank(List<RetrievalResultDTO> results,
                                          String targetRepository,
                                          String targetStrategy,
                                          String targetLanguage,
                                          String correlationId) {
        if (results == null || results.isEmpty()) {
            log.debug("[{}] No results to rank", correlationId);
            return List.of();
        }

        long startTime = System.currentTimeMillis();

        List<RankedRetrievalDTO> ranked = results.stream()
                .map(result -> buildRanked(result, targetRepository, targetStrategy, targetLanguage))
                .sorted(Comparator.comparingDouble(RankedRetrievalDTO::getRelevanceScore).reversed())
                .toList();

        long duration = System.currentTimeMillis() - startTime;

        if (log.isDebugEnabled()) {
            log.debug("[{}] Ranked {} results in {}ms - Top score: {:.2f}",
                    correlationId, ranked.size(), duration,
                    !ranked.isEmpty() ? ranked.get(0).getRelevanceScore() : 0.0);
        }

        return ranked;
    }

    private RankedRetrievalDTO buildRanked(RetrievalResultDTO result,
                                            String targetRepository,
                                            String targetStrategy,
                                            String targetLanguage) {
        double similarityScore = scoringService.normalizeScore(result.getScore());
        double repoRelevance = scoringService.calculateRepoRelevance(result, targetRepository);
        double strategyAlignment = scoringService.calculateStrategyAlignment(
                result.getStrategy(), targetStrategy);
        double recencyWeight = scoringService.calculateRecencyWeight(result.getTimestamp());
        double severityWeight = scoringService.calculateSeverityWeight(
                result.getSeverityDistribution());
        double languageRelevance = scoringService.calculateLanguageRelevance(
                result.getLanguage(), targetLanguage);

        double relevanceScore = (similarityScore * SIMILARITY_WEIGHT)
                + (repoRelevance * REPO_RELEVANCE_WEIGHT)
                + (strategyAlignment * STRATEGY_ALIGNMENT_WEIGHT)
                + (recencyWeight * RECENCY_WEIGHT)
                + (severityWeight * SEVERITY_WEIGHT);

        if (languageRelevance < 0.5 && repoRelevance < 0.7) {
            relevanceScore *= 0.8;
        }

        Map<String, Double> featureScores = new HashMap<>();
        featureScores.put("similarity", similarityScore);
        featureScores.put("repoRelevance", repoRelevance);
        featureScores.put("strategyAlignment", strategyAlignment);
        featureScores.put("recency", recencyWeight);
        featureScores.put("severity", severityWeight);
        featureScores.put("languageRelevance", languageRelevance);

        return RankedRetrievalDTO.builder()
                .retrieval(result)
                .relevanceScore(Math.round(relevanceScore * 1000.0) / 1000.0)
                .similarityScore(similarityScore)
                .repoRelevance(repoRelevance)
                .strategyAlignment(strategyAlignment)
                .recencyWeight(recencyWeight)
                .severityWeight(severityWeight)
                .featureScores(featureScores)
                .duplicate(false)
                .collapsed(false)
                .build();
    }
}
