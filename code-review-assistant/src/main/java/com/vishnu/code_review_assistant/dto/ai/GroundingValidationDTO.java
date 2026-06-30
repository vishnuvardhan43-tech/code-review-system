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
public class GroundingValidationDTO {

    private String findingText;

    private String findingFile;

    private Integer findingLine;

    private String findingSeverity;

    private boolean supportedByRetrieval;

    private double confidenceScore;

    private List<String> supportingEvidence;

    private String unsupportedReason;

    private ValidationStatus status;

    public enum ValidationStatus {
        SUPPORTED,
        PARTIALLY_SUPPORTED,
        UNSUPPORTED,
        INSUFFICIENT_EVIDENCE
    }

    public boolean isSupported() {
        return status == ValidationStatus.SUPPORTED;
    }

    public boolean requiresReview() {
        return status == ValidationStatus.UNSUPPORTED
                || status == ValidationStatus.INSUFFICIENT_EVIDENCE;
    }
}
