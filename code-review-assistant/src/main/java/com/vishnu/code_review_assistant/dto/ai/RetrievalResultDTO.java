package com.vishnu.code_review_assistant.dto.ai;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.Map;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RetrievalResultDTO {

    private String id;

    private double score;

    private String content;

    private String repository;

    private Integer prNumber;

    private String strategy;

    private String language;

    private LocalDateTime timestamp;

    private Map<String, Integer> severityDistribution;

    private int relevanceScore;

    public boolean hasContent() {
        return content != null && !content.isBlank();
    }

    public String truncateContent(int maxLength) {
        if (content == null) return "";
        if (content.length() <= maxLength) return content;
        return content.substring(0, maxLength) + "...";
    }
}
