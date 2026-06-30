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
public class RankedRetrievalDTO {

    private RetrievalResultDTO retrieval;

    private double relevanceScore;

    private double similarityScore;

    private double repoRelevance;

    private double strategyAlignment;

    private double recencyWeight;

    private double severityWeight;

    private Map<String, Double> featureScores;

    @Builder.Default
    private boolean duplicate = false;

    @Builder.Default
    private boolean collapsed = false;

    private String duplicateGroupId;

    public boolean isRelevant() {
        return relevanceScore > 0.2;
    }

    public boolean isHighConfidence() {
        return relevanceScore > 0.7;
    }
}
