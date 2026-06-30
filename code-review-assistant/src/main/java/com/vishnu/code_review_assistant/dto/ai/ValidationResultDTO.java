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
public class ValidationResultDTO {

    private ValidationAction action;

    private ConfidenceScoreDTO confidence;

    private HallucinationRiskDTO hallucinationRisk;

    private GroundingValidationDTO grounding;

    private String originalSeverity;

    private String adjustedSeverity;

    private String suppressionReason;

    private String warningMessage;

    public enum ValidationAction {
        ALLOW_PUBLISH,
        DOWNGRADE_SEVERITY,
        ADD_WARNING,
        SUPPRESS
    }

    public boolean shouldPublish() {
        return action == ValidationAction.ALLOW_PUBLISH
                || action == ValidationAction.DOWNGRADE_SEVERITY
                || action == ValidationAction.ADD_WARNING;
    }

    public boolean isSuppressed() {
        return action == ValidationAction.SUPPRESS;
    }
}
