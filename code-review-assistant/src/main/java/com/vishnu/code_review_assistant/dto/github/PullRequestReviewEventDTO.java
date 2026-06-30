package com.vishnu.code_review_assistant.dto.github;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonIgnoreProperties(ignoreUnknown = true)
public class PullRequestReviewEventDTO {

    @JsonProperty("action")
    private String action;

    @JsonProperty("review")
    private ReviewDTO review;

    @JsonProperty("pull_request")
    private PullRequestDTO pullRequest;

    @JsonProperty("repository")
    private RepositoryDTO repository;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class ReviewDTO {
        @JsonProperty("id")
        private Long id;

        @JsonProperty("body")
        private String body;

        @JsonProperty("state")
        private String state;

        @JsonProperty("commit_id")
        private String commitId;

        @JsonProperty("submitted_at")
        private String submittedAt;

        @JsonProperty("html_url")
        private String htmlUrl;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class PullRequestDTO {
        @JsonProperty("number")
        private Integer number;

        @JsonProperty("title")
        private String title;

        @JsonProperty("head")
        private BranchDTO head;

        @JsonProperty("base")
        private BranchDTO base;

        @JsonProperty("state")
        private String state;

        @JsonProperty("html_url")
        private String htmlUrl;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class BranchDTO {
        @JsonProperty("ref")
        private String ref;

        @JsonProperty("sha")
        private String sha;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class RepositoryDTO {
        @JsonProperty("full_name")
        private String fullName;

        @JsonProperty("name")
        private String name;

        @JsonProperty("owner")
        private OwnerDTO owner;

        @JsonProperty("default_branch")
        private String defaultBranch;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class OwnerDTO {
        @JsonProperty("login")
        private String login;
    }
}
