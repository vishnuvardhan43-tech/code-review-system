package com.vishnu.code_review_assistant.dto.ai;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RankedChunkDTO {

    private SemanticChunkDTO chunk;

    private double relevanceScore;

    private double changeDensity;

    private boolean securityRelevant;

    private int priorityOrder;
}
