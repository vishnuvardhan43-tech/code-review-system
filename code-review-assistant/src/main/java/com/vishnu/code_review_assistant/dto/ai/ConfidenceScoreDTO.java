package com.vishnu.code_review_assistant.dto.ai;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ConfidenceScoreDTO {

    private double overallScore;

    private double groundingStrength;

    private double retrievalRelevance;

    private double chunkPriority;

    private double severityPlausibility;

    private double categoryConsistency;

    private Map<String, Double> signalScores;

    private String explanation;

    public boolean isHighConfidence() {
        return overallScore >= 0.70;
    }

    public boolean isMediumConfidence() {
        return overallScore >= 0.40 && overallScore < 0.70;
    }

    public boolean isLowConfidence() {
        return overallScore < 0.40;
    }

    public String getLevel() {
        if (isHighConfidence()) return "HIGH";
        if (isMediumConfidence()) return "MEDIUM";
        return "LOW";
    }
}
