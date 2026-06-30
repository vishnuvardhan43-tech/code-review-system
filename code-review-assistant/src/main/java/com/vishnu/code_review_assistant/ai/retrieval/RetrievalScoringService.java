package com.vishnu.code_review_assistant.ai.retrieval;

import com.vishnu.code_review_assistant.dto.ai.RetrievalResultDTO;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Map;

@Component
public class RetrievalScoringService {

    private static final int MAX_RECENCY_DAYS = 90;
    private static final double DEFAULT_SEVERITY_WEIGHT = 0.5;

    private static final Map<String, Double> SEVERITY_MULTIPLIERS = Map.of(
            "critical", 1.0,
            "major", 0.7,
            "minor", 0.4,
            "info", 0.2
    );

    public double calculateRecencyWeight(LocalDateTime timestamp) {
        if (timestamp == null) return 0.5;

        long daysAgo = Duration.between(timestamp, LocalDateTime.now()).toDays();
        if (daysAgo <= 0) return 1.0;
        if (daysAgo >= MAX_RECENCY_DAYS) return 0.1;

        return 1.0 - ((double) daysAgo / MAX_RECENCY_DAYS) * 0.9;
    }

    public double calculateSeverityWeight(Map<String, Integer> severityDistribution) {
        if (severityDistribution == null || severityDistribution.isEmpty()) {
            return DEFAULT_SEVERITY_WEIGHT;
        }

        double totalWeight = 0.0;
        int totalIssues = 0;

        for (Map.Entry<String, Integer> entry : severityDistribution.entrySet()) {
            double multiplier = SEVERITY_MULTIPLIERS.getOrDefault(
                    entry.getKey().toLowerCase(), 0.3);
            totalWeight += multiplier * entry.getValue();
            totalIssues += entry.getValue();
        }

        if (totalIssues == 0) return DEFAULT_SEVERITY_WEIGHT;
        return Math.min(1.0, totalWeight / totalIssues);
    }

    public double calculateRepoRelevance(RetrievalResultDTO result, String targetRepository) {
        if (targetRepository == null || result.getRepository() == null) return 0.5;

        if (targetRepository.equals(result.getRepository())) return 1.0;

        String targetOrg = targetRepository.split("/")[0];
        String resultOrg = result.getRepository().split("/")[0];

        if (targetOrg.equals(resultOrg)) return 0.7;

        return 0.3;
    }

    public double calculateStrategyAlignment(String retrievalStrategy, String targetStrategy) {
        if (retrievalStrategy == null || targetStrategy == null) return 0.5;

        if (retrievalStrategy.equalsIgnoreCase(targetStrategy)) return 1.0;

        if ("SECURITY_FOCUSED".equals(targetStrategy)
                && "SECURITY_FOCUSED".equals(retrievalStrategy)) return 1.0;

        if ("FULL_REVIEW".equals(retrievalStrategy)) return 0.6;

        return 0.3;
    }

    public double normalizeScore(double raw) {
        return Math.max(0.0, Math.min(1.0, raw));
    }

    public double calculateLanguageRelevance(String retrievalLanguage, String targetLanguage) {
        if (retrievalLanguage == null || targetLanguage == null) return 0.5;
        if (retrievalLanguage.equalsIgnoreCase(targetLanguage)) return 1.0;
        return 0.3;
    }
}
