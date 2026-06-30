package com.vishnu.code_review_assistant.dto.dashboard;

import java.util.List;
import java.util.Map;

public record AnalyticsConfidenceDTO(
        double averageConfidence,
        double averageHallucinationRisk,
        long totalSuppressed,
        long totalDowngraded,
        long totalIssues,
        double suppressionRate,
        List<Map<String, Object>> confidenceDistribution,
        List<Map<String, Object>> severityDistribution,
        List<Map<String, Object>> categoryDistribution,
        List<Map<String, Object>> hallucinationTypes,
        String note
) {}
