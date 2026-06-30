package com.vishnu.code_review_assistant.dto.github;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class GitHubReviewThreadDTO {

    private String path;

    private Integer position;

    private Integer line;

    private String side;

    private String body;
}
