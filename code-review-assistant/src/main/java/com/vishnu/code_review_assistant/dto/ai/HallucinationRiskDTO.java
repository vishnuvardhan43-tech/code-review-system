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
public class HallucinationRiskDTO {

    private double riskScore;

    private RiskLevel riskLevel;

    private List<String> detectedPatterns;

    private List<String> flaggedPhrases;

    private boolean fabricatedVulnerability;

    private boolean invalidFileReference;

    private boolean exaggeratedClaim;

    private boolean impossibleSeverity;

    private String explanation;

    public enum RiskLevel {
        NONE,
        LOW,
        MEDIUM,
        HIGH,
        CRITICAL
    }

    public boolean isRisky() {
        return riskLevel == RiskLevel.HIGH || riskLevel == RiskLevel.CRITICAL;
    }

    public boolean requiresSuppression() {
        return riskLevel == RiskLevel.CRITICAL || fabricatedVulnerability;
    }
}
