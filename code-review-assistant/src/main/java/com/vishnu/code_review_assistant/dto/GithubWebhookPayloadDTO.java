package com.vishnu.code_review_assistant.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * GitHub webhook payload DTO.
 * Maps incoming GitHub pull request webhook events.
 * 
 * GitHub sends webhook payloads with snake_case naming.
 * This DTO handles conversion to camelCase Java properties.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonIgnoreProperties(ignoreUnknown = true)
public class GithubWebhookPayloadDTO {
    
    /**
     * Webhook action (opened, synchronize, etc.).
     */
    @JsonProperty("action")
    private String action;

    /**
     * The pull request object containing details.
     */
    @JsonProperty("pull_request")
    private PullRequestDTO pullRequest;

    /**
     * The repository object containing repo details.
     */
    @JsonProperty("repository")
    private RepositoryDTO repository;

    /**
     * Webhook event type (from X-GitHub-Event header).
     * Not in JSON body, added separately.
     */
    private String eventType;

    /**
     * GitHub webhook delivery ID (unique per delivery).
     * From X-GitHub-Delivery header, added separately.
     */
    private String deliveryId;

    /**
     * Pull request details DTO.
     */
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

        @JsonProperty("diff_url")
        private String diffUrl;

        @JsonProperty("html_url")
        private String htmlUrl;

        /**
         * Branch details DTO.
         */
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
    }

    /**
     * Repository details DTO.
     */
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

        /**
         * Repository owner DTO.
         */
        @Data
        @NoArgsConstructor
        @AllArgsConstructor
        @Builder
        @JsonIgnoreProperties(ignoreUnknown = true)
        public static class OwnerDTO {
            @JsonProperty("login")
            private String login;

            @JsonProperty("type")
            private String type;
        }
    }
}
