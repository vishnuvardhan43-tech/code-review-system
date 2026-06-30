package com.vishnu.code_review_assistant.dto.ai;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReviewReliabilityDTO {

    private double overallReliability;

    private double averageConfidence;

    private double unsupportedFindingRatio;

    private double hallucinationRiskRate;

    private double suppressionRate;

    private int totalIssues;

    private int suppressedCount;

    private int severityDowngrades;

    private List<Double> issueConfidenceScores;

    private ReliabilityLevel reliabilityLevel;

    private String assessment;

    public enum ReliabilityLevel {
        HIGH,
        MODERATE,
        LOW,
        UNRELIABLE
    }

    public boolean isTrustworthy() {
        return reliabilityLevel == ReliabilityLevel.HIGH;
    }
}
