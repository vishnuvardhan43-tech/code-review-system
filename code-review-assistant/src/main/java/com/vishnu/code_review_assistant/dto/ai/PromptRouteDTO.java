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
public class PromptRouteDTO {

    private String systemPromptVariant;

    private String languageSpecialization;

    private String strategyInstruction;

    private String repositoryContext;

    private List<String> composedLayers;

    private int totalLayers;

    public String getLayerSummary() {
        return String.join(" → ", composedLayers);
    }
}
