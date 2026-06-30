package com.vishnu.code_review_assistant.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;

import java.util.Collections;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonIgnoreProperties(ignoreUnknown = true)
public class AIReviewOutput {

    @JsonProperty("summary")
    @JsonAlias({"Summary"})
    private String summary;

    @JsonProperty("overallScore")
    @JsonAlias({"Overall Score", "overall_score"})
    private Double overallScore;

    @JsonProperty("strengths")
    @JsonAlias({"Strengths"})
    private List<String> strengths;

    @JsonProperty("concerns")
    @JsonAlias({"Concerns"})
    private List<String> concerns;

    @JsonProperty("issues")
    @JsonAlias({"Issues"})
    private List<ReviewIssue> issues;

    public boolean hasIssues() {
        return issues != null && !issues.isEmpty();
    }

    public boolean isValid() {
        return summary != null && !summary.isBlank() && overallScore != null;
    }

    public static AIReviewOutput fallback(String errorMessage) {
        return AIReviewOutput.builder()
                .summary("AI review generation failed. " + errorMessage)
                .overallScore(0.0)
                .strengths(List.of())
                .concerns(List.of("AI review could not be completed"))
                .issues(List.of())
                .build();
    }

    public static AIReviewOutput empty() {
        return AIReviewOutput.builder()
                .summary("No significant issues found.")
                .overallScore(10.0)
                .strengths(List.of("Code changes look clean"))
                .concerns(List.of())
                .issues(List.of())
                .build();
    }

    @Getter
    @Setter
    @ToString
    @EqualsAndHashCode
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class ReviewIssue {

        @JsonProperty("severity")
        @JsonAlias({"Severity"})
        private String severity;

        @JsonProperty("category")
        @JsonAlias({"Category"})
        private String category;

        @JsonProperty("file")
        @JsonAlias({"File"})
        private String file;

        @JsonProperty("line")
        @JsonAlias({"Line"})
        private Integer line;

        @JsonProperty("message")
        @JsonAlias({"Message"})
        private String message;

        @JsonProperty("suggestion")
        @JsonAlias({"Suggestion"})
        private String suggestion;

        @JsonProperty("confidence")
        @JsonAlias({"Confidence"})
        private Double confidence;

        public String toFormattedString() {
            return String.format("[%s] [%s] %s:%d - %s",
                    severity != null ? severity.toUpperCase() : "INFO",
                    category != null ? category.toUpperCase() : "GENERAL",
                    file != null ? file : "unknown",
                    line != null ? line : 0,
                    message != null ? message : "No description");
        }
    }
}
