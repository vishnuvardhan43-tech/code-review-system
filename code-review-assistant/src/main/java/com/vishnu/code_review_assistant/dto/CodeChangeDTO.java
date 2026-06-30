package com.vishnu.code_review_assistant.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * Code changes extracted from GitHub PR diff.
 * Represents a single file change with added/removed/modified lines.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CodeChangeDTO {
    
    /**
     * File path relative to repo root.
     */
    private String filePath;

    /**
     * File status: added, modified, deleted, renamed.
     */
    private String status;

    /**
     * Number of additions.
     */
    private Integer additions;

    /**
     * Number of deletions.
     */
    private Integer deletions;

    /**
     * Raw unified diff format.
     */
    private String diffContent;

    /**
     * Parsed line changes (for structured analysis).
     */
    private List<LineChangeDTO> lineChanges;

    /**
     * Single line change.
     */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class LineChangeDTO {
        /**
         * Line number in new file.
         */
        private Integer newLineNumber;

        /**
         * Line number in old file.
         */
        private Integer oldLineNumber;

        /**
         * Change type: added, removed, context.
         */
        private String changeType;

        /**
         * The line content.
         */
        private String content;
    }
}
