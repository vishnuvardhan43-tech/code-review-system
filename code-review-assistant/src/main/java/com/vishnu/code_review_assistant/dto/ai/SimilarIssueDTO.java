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
public class SimilarIssueDTO {

    private String patternId;

    private String patternType;

    private String description;

    private int occurrenceCount;

    private List<String> associatedFiles;

    private List<String> previousPRs;

    private double averageSeverity;

    private boolean recurring;

    public boolean isRecurringPattern() {
        return occurrenceCount > 2;
    }
}
