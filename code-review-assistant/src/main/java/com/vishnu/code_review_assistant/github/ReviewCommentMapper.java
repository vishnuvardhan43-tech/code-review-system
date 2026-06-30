package com.vishnu.code_review_assistant.github;

import com.vishnu.code_review_assistant.dto.AIReviewOutput;
import com.vishnu.code_review_assistant.dto.github.GitHubReviewThreadDTO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

@Slf4j
@Component
public class ReviewCommentMapper {

    private static final int MAX_BODY_LENGTH = 65535;

    public GitHubReviewThreadDTO mapIssue(AIReviewOutput.ReviewIssue issue) {
        if (issue.getFile() == null || issue.getFile().isBlank()) {
            return null;
        }

        String body = buildCommentBody(issue);
        if (body == null) {
            return null;
        }

        String side = determineSide(issue);
        Integer line = issue.getLine();

        // If no line number, use position or skip line-specific placement
        if (line == null || line <= 0) {
            return null;
        }

        return GitHubReviewThreadDTO.builder()
                .path(issue.getFile())
                .line(line)
                .side(side)
                .body(body)
                .build();
    }

    public String buildCommentBody(AIReviewOutput.ReviewIssue issue) {
        StringBuilder sb = new StringBuilder();

        String severity = issue.getSeverity() != null ? issue.getSeverity().toUpperCase() : "INFO";
        sb.append("**[").append(severity).append("]** ");

        if (issue.getCategory() != null && !issue.getCategory().isBlank()) {
            sb.append("`").append(issue.getCategory()).append("` ");
        }

        sb.append("\n\n");

        if (issue.getMessage() != null && !issue.getMessage().isBlank()) {
            sb.append(issue.getMessage()).append("\n\n");
        }

        if (issue.getSuggestion() != null && !issue.getSuggestion().isBlank()) {
            sb.append("**Suggestion:** ").append(issue.getSuggestion()).append("\n");
        }

        String result = sb.toString().trim();
        if (result.length() > MAX_BODY_LENGTH) {
            result = result.substring(0, MAX_BODY_LENGTH);
        }

        return result.isEmpty() ? null : result;
    }

    private String determineSide(AIReviewOutput.ReviewIssue issue) {
        String status = issue.getCategory();
        if ("deleted".equalsIgnoreCase(status) || "removed".equalsIgnoreCase(status)) {
            return "LEFT";
        }
        return "RIGHT";
    }
}
