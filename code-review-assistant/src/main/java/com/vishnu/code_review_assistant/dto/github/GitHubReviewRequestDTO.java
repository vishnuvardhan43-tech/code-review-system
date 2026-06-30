package com.vishnu.code_review_assistant.dto.github;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class GitHubReviewRequestDTO {

    private String commitId;

    private String body;

    private String event;

    private List<GitHubReviewThreadDTO> comments;
}
