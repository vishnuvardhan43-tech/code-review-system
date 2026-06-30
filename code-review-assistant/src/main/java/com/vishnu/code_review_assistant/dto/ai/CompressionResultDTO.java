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
public class CompressionResultDTO {

    private int originalTokens;

    private int compressedTokens;

    private int savedTokens;

    private double compressionRatio;

    private List<SemanticChunkDTO> chunks;

    private List<String> compressionDecisions;

    private int totalChunksBefore;

    private int totalChunksAfter;

    public boolean hasCompression() {
        return savedTokens > 0;
    }

    public String getSummary() {
        return String.format("%d→%d tokens (%d saved, %.1f%%), %d→%d chunks",
                originalTokens, compressedTokens, savedTokens, compressionRatio * 100,
                totalChunksBefore, totalChunksAfter);
    }
}
