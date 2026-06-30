package com.vishnu.code_review_assistant.ai.validation;

import com.vishnu.code_review_assistant.dto.ai.ReviewReliabilityDTO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;

@Slf4j
@Service
public class ReliabilityAssessmentService {

    public ReviewReliabilityDTO assess(AIValidationService.AIReviewValidationResult validationResult,
                                        List<Double> confidenceScores,
                                        String correlationId) {
        if (validationResult == null || confidenceScores == null || confidenceScores.isEmpty()) {
            return ReviewReliabilityDTO.builder()
                    .overallReliability(0.5)
                    .averageConfidence(0.5)
                    .unsupportedFindingRatio(0.0)
                    .hallucinationRiskRate(0.0)
                    .suppressionRate(0.0)
                    .totalIssues(0)
                    .suppressedCount(0)
                    .severityDowngrades(0)
                    .issueConfidenceScores(List.of())
                    .reliabilityLevel(ReviewReliabilityDTO.ReliabilityLevel.MODERATE)
                    .assessment("Insufficient data for reliability assessment")
                    .build();
        }

        int totalOriginal = validationResult.validatedReview().getIssues().size()
                + validationResult.suppressedCount();
        int suppressedCount = validationResult.suppressedCount();
        int severityDowngrades = validationResult.severityDowngrades();

        double averageConfidence = confidenceScores.stream()
                .mapToDouble(Double::doubleValue)
                .average()
                .orElse(0.5);

        double unsupportedRatio = totalOriginal > 0
                ? (double) suppressedCount / totalOriginal : 0.0;

        double hallucinationRate = totalOriginal > 0
                ? (double) (suppressedCount + severityDowngrades) / totalOriginal : 0.0;

        double suppressionRate = totalOriginal > 0
                ? (double) suppressedCount / totalOriginal : 0.0;

        double overallReliability = calculateOverallReliability(
                averageConfidence, unsupportedRatio, hallucinationRate);

        ReviewReliabilityDTO.ReliabilityLevel level = resolveReliabilityLevel(overallReliability);

        String assessment = buildAssessment(level, averageConfidence, unsupportedRatio, totalOriginal);

        ReviewReliabilityDTO reliability = ReviewReliabilityDTO.builder()
                .overallReliability(Math.round(overallReliability * 100.0) / 100.0)
                .averageConfidence(Math.round(averageConfidence * 100.0) / 100.0)
                .unsupportedFindingRatio(Math.round(unsupportedRatio * 100.0) / 100.0)
                .hallucinationRiskRate(Math.round(hallucinationRate * 100.0) / 100.0)
                .suppressionRate(Math.round(suppressionRate * 100.0) / 100.0)
                .totalIssues(totalOriginal)
                .suppressedCount(suppressedCount)
                .severityDowngrades(severityDowngrades)
                .issueConfidenceScores(confidenceScores)
                .reliabilityLevel(level)
                .assessment(assessment)
                .build();

        log.info("[{}] Reliability assessment - Level: {}, Score: {}, AvgConfidence: {}, "
                        + "Suppressed: {}/{}, Downgrades: {}",
                correlationId, level, reliability.getOverallReliability(),
                averageConfidence, suppressedCount, totalOriginal, severityDowngrades);

        return reliability;
    }

    private double calculateOverallReliability(double avgConfidence,
                                                double unsupportedRatio,
                                                double hallucinationRate) {
        double confidenceScore = avgConfidence;
        double penalty = (unsupportedRatio * 0.5) + (hallucinationRate * 0.3);
        return Math.max(0.1, Math.min(1.0, confidenceScore - penalty));
    }

    private ReviewReliabilityDTO.ReliabilityLevel resolveReliabilityLevel(double score) {
        if (score >= 0.75) return ReviewReliabilityDTO.ReliabilityLevel.HIGH;
        if (score >= 0.50) return ReviewReliabilityDTO.ReliabilityLevel.MODERATE;
        if (score >= 0.25) return ReviewReliabilityDTO.ReliabilityLevel.LOW;
        return ReviewReliabilityDTO.ReliabilityLevel.UNRELIABLE;
    }

    private String buildAssessment(ReviewReliabilityDTO.ReliabilityLevel level,
                                    double avgConfidence,
                                    double unsupportedRatio,
                                    int totalIssues) {
        return switch (level) {
            case HIGH -> String.format(
                    "Review is reliable (confidence=%.0f%%, %d issues, %.0f%% unsupported)",
                    avgConfidence * 100, totalIssues, unsupportedRatio * 100);
            case MODERATE -> String.format(
                    "Review is moderately reliable (confidence=%.0f%%, %d issues, %.0f%% unsupported)",
                    avgConfidence * 100, totalIssues, unsupportedRatio * 100);
            case LOW -> String.format(
                    "Review has low reliability (confidence=%.0f%%, %d issues, %.0f%% unsupported) — review with caution",
                    avgConfidence * 100, totalIssues, unsupportedRatio * 100);
            case UNRELIABLE -> String.format(
                    "Review is unreliable (confidence=%.0f%%, %d issues, %.0f%% unsupported) — significant validation required",
                    avgConfidence * 100, totalIssues, unsupportedRatio * 100);
        };
    }
}
