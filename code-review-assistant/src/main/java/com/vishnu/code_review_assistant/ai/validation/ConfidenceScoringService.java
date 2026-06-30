package com.vishnu.code_review_assistant.ai.validation;

import com.vishnu.code_review_assistant.dto.AIReviewOutput;
import com.vishnu.code_review_assistant.dto.ai.ConfidenceScoreDTO;
import com.vishnu.code_review_assistant.dto.ai.GroundingValidationDTO;
import com.vishnu.code_review_assistant.dto.ai.RankedChunkDTO;
import com.vishnu.code_review_assistant.dto.ai.RankedRetrievalDTO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@Service
public class ConfidenceScoringService {

    private static final double GROUNDING_WEIGHT = 0.35;
    private static final double RETRIEVAL_WEIGHT = 0.25;
    private static final double CHUNK_WEIGHT = 0.15;
    private static final double SEVERITY_WEIGHT = 0.15;
    private static final double CATEGORY_WEIGHT = 0.10;

    public ConfidenceScoreDTO scoreIssue(AIReviewOutput.ReviewIssue issue,
                                          GroundingValidationDTO grounding,
                                          List<RankedRetrievalDTO> retrievals,
                                          List<RankedChunkDTO> rankedChunks,
                                          String correlationId) {
        Map<String, Double> signals = new HashMap<>();

        double groundingStrength = calculateGroundingStrength(grounding);
        signals.put("groundingStrength", groundingStrength);

        double retrievalRelevance = calculateRetrievalRelevance(issue, retrievals);
        signals.put("retrievalRelevance", retrievalRelevance);

        double chunkPriority = calculateChunkPriority(issue, rankedChunks);
        signals.put("chunkPriority", chunkPriority);

        double severityPlausibility = calculateSeverityPlausibility(issue, grounding);
        signals.put("severityPlausibility", severityPlausibility);

        double categoryConsistency = calculateCategoryConsistency(issue);
        signals.put("categoryConsistency", categoryConsistency);

        double overallScore = (groundingStrength * GROUNDING_WEIGHT)
                + (retrievalRelevance * RETRIEVAL_WEIGHT)
                + (chunkPriority * CHUNK_WEIGHT)
                + (severityPlausibility * SEVERITY_WEIGHT)
                + (categoryConsistency * CATEGORY_WEIGHT);

        overallScore = Math.max(0.0, Math.min(1.0, overallScore));

        String explanation = buildExplanation(signals, overallScore);

        return ConfidenceScoreDTO.builder()
                .overallScore(Math.round(overallScore * 100.0) / 100.0)
                .groundingStrength(groundingStrength)
                .retrievalRelevance(retrievalRelevance)
                .chunkPriority(chunkPriority)
                .severityPlausibility(severityPlausibility)
                .categoryConsistency(categoryConsistency)
                .signalScores(signals)
                .explanation(explanation)
                .build();
    }

    private double calculateGroundingStrength(GroundingValidationDTO grounding) {
        if (grounding == null) return 0.3;

        return switch (grounding.getStatus()) {
            case SUPPORTED -> 0.9;
            case PARTIALLY_SUPPORTED -> 0.6;
            case INSUFFICIENT_EVIDENCE -> 0.3;
            case UNSUPPORTED -> 0.1;
        };
    }

    private double calculateRetrievalRelevance(AIReviewOutput.ReviewIssue issue,
                                                List<RankedRetrievalDTO> retrievals) {
        if (retrievals == null || retrievals.isEmpty()) return 0.3;
        if (issue == null || issue.getFile() == null) return 0.4;

        double maxRelevance = retrievals.stream()
                .mapToDouble(RankedRetrievalDTO::getRelevanceScore)
                .max()
                .orElse(0.0);

        boolean fileInRetrievals = retrievals.stream()
                .filter(r -> r.getRetrieval() != null && r.getRetrieval().hasContent())
                .anyMatch(r -> r.getRetrieval().getContent().contains(issue.getFile()));

        double score = maxRelevance * 0.6;
        if (fileInRetrievals) score += 0.3;

        return Math.min(1.0, score);
    }

    private double calculateChunkPriority(AIReviewOutput.ReviewIssue issue,
                                           List<RankedChunkDTO> rankedChunks) {
        if (rankedChunks == null || rankedChunks.isEmpty() || issue == null) return 0.5;

        return rankedChunks.stream()
                .filter(c -> c.getChunk() != null)
                .filter(c -> issue.getFile() == null
                        || c.getChunk().getFilePath() == null
                        || c.getChunk().getFilePath().contains(issue.getFile()))
                .mapToDouble(c -> {
                    double base = c.getRelevanceScore();
                    if (c.isSecurityRelevant()) base += 0.2;
                    return Math.min(1.0, base);
                })
                .max()
                .orElse(0.5);
    }

    private double calculateSeverityPlausibility(AIReviewOutput.ReviewIssue issue,
                                                  GroundingValidationDTO grounding) {
        if (issue == null || issue.getSeverity() == null) return 0.5;

        if (grounding == null) {
            return "critical".equalsIgnoreCase(issue.getSeverity()) ? 0.3 : 0.5;
        }

        if ("critical".equalsIgnoreCase(issue.getSeverity())) {
            return grounding.isSupported() ? 0.8 : 0.2;
        }

        if ("major".equalsIgnoreCase(issue.getSeverity())) {
            return grounding.isSupported() ? 0.9 : 0.4;
        }

        return 0.7;
    }

    private double calculateCategoryConsistency(AIReviewOutput.ReviewIssue issue) {
        if (issue == null || issue.getCategory() == null || issue.getSeverity() == null) return 0.5;

        String cat = issue.getCategory().toLowerCase();
        String sev = issue.getSeverity().toLowerCase();

        if ("bug".equals(cat) && "info".equals(sev)) return 0.3;
        if ("style".equals(cat) && "critical".equals(sev)) return 0.2;
        if ("documentation".equals(cat) && "critical".equals(sev)) return 0.3;

        if ("security".equals(cat) && ("critical".equals(sev) || "major".equals(sev))) return 0.9;
        if ("bug".equals(cat) && ("critical".equals(sev) || "major".equals(sev))) return 0.8;

        return 0.7;
    }

    private String buildExplanation(Map<String, Double> signals, double overallScore) {
        StringBuilder sb = new StringBuilder();
        sb.append("Confidence: ").append(String.format("%.0f", overallScore * 100)).append("% (");

        if (signals.getOrDefault("groundingStrength", 0.0) >= 0.7) {
            sb.append("strong grounding");
        } else if (signals.getOrDefault("groundingStrength", 0.0) >= 0.4) {
            sb.append("partial grounding");
        } else {
            sb.append("weak grounding");
        }

        double retrieval = signals.getOrDefault("retrievalRelevance", 0.0);
        if (retrieval >= 0.7) sb.append(", strong retrieval");
        else if (retrieval < 0.4) sb.append(", limited retrieval");

        sb.append(")");
        return sb.toString();
    }
}
