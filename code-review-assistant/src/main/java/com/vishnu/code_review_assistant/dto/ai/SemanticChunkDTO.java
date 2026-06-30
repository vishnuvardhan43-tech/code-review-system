package com.vishnu.code_review_assistant.dto.ai;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SemanticChunkDTO {

    private String chunkId;

    private String filePath;

    private int startLine;

    private int endLine;

    private String chunkType;

    private String content;

    private String language;

    private int estimatedTokens;

    private String parentFileStatus;

    private int overlapSize;
}
