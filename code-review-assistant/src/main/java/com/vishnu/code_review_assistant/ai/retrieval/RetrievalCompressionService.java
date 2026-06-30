package com.vishnu.code_review_assistant.ai.retrieval;

import com.vishnu.code_review_assistant.dto.ai.RankedRetrievalDTO;
import com.vishnu.code_review_assistant.dto.ai.RetrievalResultDTO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

@Slf4j
@Service
public class RetrievalCompressionService {

    private static final int MAX_RETRIEVALS = 8;
    private static final int MAX_RETRIEVAL_LENGTH = 500;

    private static final double HIGH_CONFIDENCE_THRESHOLD = 0.7;
    private static final double LOW_PRIORITY_THRESHOLD = 0.3;

    public CompressionResult compress(List<RankedRetrievalDTO> ranked,
                                       String correlationId) {
        if (ranked == null || ranked.isEmpty()) {
            return new CompressionResult(List.of(), 0, 0, 0);
        }

        long startTime = System.currentTimeMillis();
        int originalTokenEstimate = estimateTokens(ranked);

        List<RankedRetrievalDTO> compressed = new ArrayList<>();
        int preserved = 0;
        int summarized = 0;

        for (RankedRetrievalDTO rankedResult : ranked) {
            if (rankedResult.isDuplicate()) continue;

            if (compressed.size() >= MAX_RETRIEVALS) {
                if (!rankedResult.isHighConfidence()) continue;

                RankedRetrievalDTO lowest = compressed.stream()
                        .min(Comparator.comparingDouble(RankedRetrievalDTO::getRelevanceScore))
                        .orElse(null);

                if (lowest != null
                        && rankedResult.getRelevanceScore() > lowest.getRelevanceScore()
                        && !isSecurityCritical(lowest)) {
                    compressed.remove(lowest);
                    compressed.add(rankedResult);
                    preserved++;
                }
                continue;
            }

            if (shouldSummarize(rankedResult)) {
                RankedRetrievalDTO summarizedResult = summarizeRetrieval(rankedResult);
                compressed.add(summarizedResult);
                summarized++;
            } else {
                compressed.add(rankedResult);
                preserved++;
            }
        }

        compressed.sort(Comparator.comparingDouble(
                RankedRetrievalDTO::getRelevanceScore).reversed());

        int compressedTokenEstimate = estimateTokens(compressed);
        int savedTokens = originalTokenEstimate - compressedTokenEstimate;
        long duration = System.currentTimeMillis() - startTime;

        log.info("[{}] Retrieval compression - Input: {}, Output: {}, Preserved: {}, "
                        + "Summarized: {}, Tokens: {}→{} ({} saved), Duration: {}ms",
                correlationId, ranked.size(), compressed.size(), preserved, summarized,
                originalTokenEstimate, compressedTokenEstimate, savedTokens, duration);

        return new CompressionResult(compressed, savedTokens, preserved, summarized);
    }

    private boolean shouldSummarize(RankedRetrievalDTO ranked) {
        if (ranked.isHighConfidence()) return false;
        if (isSecurityCritical(ranked)) return false;

        RetrievalResultDTO retrieval = ranked.getRetrieval();
        if (retrieval == null || !retrieval.hasContent()) return false;

        return ranked.getRelevanceScore() < LOW_PRIORITY_THRESHOLD
                || retrieval.getContent().length() > MAX_RETRIEVAL_LENGTH * 2;
    }

    private boolean isSecurityCritical(RankedRetrievalDTO ranked) {
        RetrievalResultDTO retrieval = ranked.getRetrieval();
        if (retrieval == null || retrieval.getContent() == null) return false;

        String content = retrieval.getContent().toLowerCase();
        return content.contains("security") || content.contains("vulnerability")
                || content.contains("injection") || content.contains("authentication");
    }

    private RankedRetrievalDTO summarizeRetrieval(RankedRetrievalDTO original) {
        RetrievalResultDTO retrieval = original.getRetrieval();
        if (retrieval == null || !retrieval.hasContent()) return original;

        String content = retrieval.getContent();
        String summary;

        if (content.length() <= MAX_RETRIEVAL_LENGTH) {
            summary = content;
        } else {
            String firstLine = content.split("\n", 2)[0];
            summary = firstLine.substring(0, Math.min(firstLine.length(), MAX_RETRIEVAL_LENGTH));
            if (content.length() > summary.length()) {
                summary += "\n... [summarized: " + (content.length() - summary.length()) + " chars omitted]";
            }
        }

        RetrievalResultDTO summarizedRetrieval = RetrievalResultDTO.builder()
                .id(retrieval.getId())
                .score(retrieval.getScore())
                .content(summary)
                .repository(retrieval.getRepository())
                .prNumber(retrieval.getPrNumber())
                .strategy(retrieval.getStrategy())
                .language(retrieval.getLanguage())
                .timestamp(retrieval.getTimestamp())
                .severityDistribution(retrieval.getSeverityDistribution())
                .build();

        return RankedRetrievalDTO.builder()
                .retrieval(summarizedRetrieval)
                .relevanceScore(original.getRelevanceScore())
                .similarityScore(original.getSimilarityScore())
                .repoRelevance(original.getRepoRelevance())
                .strategyAlignment(original.getStrategyAlignment())
                .recencyWeight(original.getRecencyWeight())
                .severityWeight(original.getSeverityWeight())
                .featureScores(original.getFeatureScores())
                .duplicate(false)
                .collapsed(true)
                .build();
    }

    private int estimateTokens(List<RankedRetrievalDTO> retrievals) {
        return retrievals.stream()
                .filter(r -> r.getRetrieval() != null && r.getRetrieval().hasContent())
                .mapToInt(r -> r.getRetrieval().getContent().length() / 4)
                .sum();
    }

    public record CompressionResult(
            List<RankedRetrievalDTO> retrievals,
            int savedTokens,
            int preservedCount,
            int summarizedCount
    ) {}
}
