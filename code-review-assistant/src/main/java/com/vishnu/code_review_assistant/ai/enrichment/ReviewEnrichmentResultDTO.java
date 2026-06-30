package com.vishnu.code_review_assistant.ai.enrichment;

import com.vishnu.code_review_assistant.dto.CodeChangeDTO;

import java.util.List;

public record ReviewEnrichmentResultDTO(
        String filePath,
        Integer line,
        String codeContext,
        String remediationSuggestion,
        String referencedPattern,
        String enrichmentSummary
) {
    public boolean hasCodeContext() {
        return codeContext != null && !codeContext.isBlank();
    }

    public boolean hasRemediation() {
        return remediationSuggestion != null && !remediationSuggestion.isBlank();
    }

    public static ReviewEnrichmentResultDTO empty(String filePath, Integer line) {
        return new ReviewEnrichmentResultDTO(filePath, line, null, null, null, null);
    }
}
