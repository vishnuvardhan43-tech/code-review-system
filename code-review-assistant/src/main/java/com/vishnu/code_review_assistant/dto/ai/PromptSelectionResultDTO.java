package com.vishnu.code_review_assistant.dto.ai;

import com.vishnu.code_review_assistant.ai.prompt.ReviewStrategy;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PromptSelectionResultDTO {

    private ReviewStrategy strategy;

    private String systemPromptVariant;

    private String languageSpecialization;

    private CompressionLevel compressionLevel;

    private String detectedLanguage;

    private boolean hasSecurityChunks;

    private boolean hasPerformanceChunks;

    private int totalChunks;

    private int estimatedTokenDemand;

    private int tokenBudget;

    public enum CompressionLevel {
        NONE,
        MODERATE,
        AGGRESSIVE
    }

    public boolean needsCompression() {
        return compressionLevel != CompressionLevel.NONE;
    }

    public double getTokenPressureRatio() {
        if (tokenBudget <= 0) return 1.0;
        return (double) estimatedTokenDemand / tokenBudget;
    }
}
