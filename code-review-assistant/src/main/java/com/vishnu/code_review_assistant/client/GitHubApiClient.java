package com.vishnu.code_review_assistant.client;

import com.vishnu.code_review_assistant.config.GitHubProperties;
import com.vishnu.code_review_assistant.dto.github.GitHubReviewRequestDTO;
import com.vishnu.code_review_assistant.exception.GitHubException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientResponseException;

import java.time.Duration;
import java.util.concurrent.CompletableFuture;

/**
 * HTTP client for GitHub REST API.
 * Handles code extraction, review posting, and PR management.
 */
@Slf4j
@Component
public class GitHubApiClient {
    
    private final WebClient githubWebClient;
    private final GitHubProperties githubProperties;

    public GitHubApiClient(WebClient githubWebClient, GitHubProperties githubProperties) {
        this.githubWebClient = githubWebClient;
        this.githubProperties = githubProperties;
    }

    public CompletableFuture<String> getPullRequestDiff(String owner, String repo, Integer prNumber, String correlationId) {
        log.debug("[{}] Fetching PR diff - Repo: {}/{}, PR: {}", correlationId, owner, repo, prNumber);

        try {
            return githubWebClient.get()
                    .uri("/repos/{owner}/{repo}/pulls/{number}", owner, repo, prNumber)
                    .header("Accept", "application/vnd.github.v3.diff")
                    .retrieve()
                    .bodyToMono(String.class)
                    .timeout(Duration.ofSeconds(githubProperties.getTimeoutSeconds()))
                    .toFuture()
                    .exceptionally(error -> {
                        log.error("[{}] Error fetching PR diff: {}", correlationId, error.getMessage());
                        throw new GitHubException("Error fetching diff: " + error.getMessage(), error);
                    });

        } catch (Exception e) {
            log.error("[{}] Error preparing GitHub request", correlationId, e);
            throw new GitHubException("Error preparing request: " + e.getMessage(), e);
        }
    }

    public CompletableFuture<PullRequestInfo> getPullRequestInfo(String owner, String repo, Integer prNumber, String correlationId) {
        log.debug("[{}] Fetching PR info - Repo: {}/{}, PR: {}", correlationId, owner, repo, prNumber);
        try {
            return githubWebClient.get()
                    .uri("/repos/{owner}/{repo}/pulls/{number}", owner, repo, prNumber)
                    .retrieve()
                    .bodyToMono(PullRequestInfo.class)
                    .timeout(Duration.ofSeconds(githubProperties.getTimeoutSeconds()))
                    .toFuture()
                    .exceptionally(error -> {
                        log.error("[{}] Error fetching PR info: {}", correlationId, error.getMessage());
                        throw new GitHubException("Error fetching PR info: " + error.getMessage(), error);
                    });
        } catch (Exception e) {
            log.error("[{}] Error preparing PR info request", correlationId, e);
            throw new GitHubException("Error preparing PR info request: " + e.getMessage(), e);
        }
    }

    public CompletableFuture<Long> postReviewComment(String owner, String repo, Integer prNumber,
                                                      String reviewBody, String correlationId) {
        log.debug("[{}] Posting review comment - Repo: {}/{}, PR: {}", correlationId, owner, repo, prNumber);

        try {
            var requestBody = GitHubCommentRequestDTO.builder()
                    .body(reviewBody)
                    .build();

            return githubWebClient.post()
                    .uri("/repos/{owner}/{repo}/issues/{number}/comments", owner, repo, prNumber)
                    .contentType(MediaType.APPLICATION_JSON)
                    .bodyValue(requestBody)
                    .retrieve()
                    .bodyToMono(GitHubCommentResponseDTO.class)
                    .timeout(Duration.ofSeconds(githubProperties.getTimeoutSeconds()))
                    .toFuture()
                    .thenApply(response -> {
                        log.info("[{}] Review comment posted - CommentId: {}", correlationId, response.getId());
                        return response.getId();
                    })
                    .exceptionally(error -> {
                        log.error("[{}] Error posting review: {}", correlationId, error.getMessage());
                        throw new GitHubException("Error posting review: " + error.getMessage(), error);
                    });

        } catch (Exception e) {
            log.error("[{}] Error preparing GitHub comment request", correlationId, e);
            throw new GitHubException("Error preparing request: " + e.getMessage(), e);
        }
    }

    public CompletableFuture<Long> postPrReview(String owner, String repo, Integer prNumber,
                                                  GitHubReviewRequestDTO reviewRequest, String correlationId) {
        log.debug("[{}] Posting PR review - Repo: {}/{}, PR: {}, Comments: {}",
                correlationId, owner, repo, prNumber,
                reviewRequest.getComments() != null ? reviewRequest.getComments().size() : 0);

        try {
            return githubWebClient.post()
                    .uri("/repos/{owner}/{repo}/pulls/{number}/reviews", owner, repo, prNumber)
                    .contentType(MediaType.APPLICATION_JSON)
                    .bodyValue(reviewRequest)
                    .retrieve()
                    .bodyToMono(GitHubPrReviewResponseDTO.class)
                    .timeout(Duration.ofSeconds(githubProperties.getTimeoutSeconds()))
                    .toFuture()
                    .thenApply(response -> {
                        log.info("[{}] PR review posted - ReviewId: {}", correlationId, response.getId());
                        return response.getId();
                    })
                    .exceptionally(error -> {
                        log.error("[{}] Error posting PR review: {}", correlationId, error.getMessage());
                        throw new GitHubException("Error posting PR review: " + error.getMessage(), error);
                    });

        } catch (Exception e) {
            log.error("[{}] Error preparing PR review request", correlationId, e);
            throw new GitHubException("Error preparing request: " + e.getMessage(), e);
        }
    }

    public CompletableFuture<String> getCompareDiff(String owner, String repo,
                                                     String baseSha, String headSha,
                                                     String correlationId) {
        log.debug("[{}] Fetching compare diff - Repo: {}/{}, Base: {}, Head: {}",
                correlationId, owner, repo, baseSha, headSha);

        return githubWebClient.get()
                .uri("/repos/{owner}/{repo}/compare/{base}...{head}", owner, repo, baseSha, headSha)
                .header("Accept", "application/vnd.github.v3.diff")
                .retrieve()
                .bodyToMono(String.class)
                .timeout(Duration.ofSeconds(githubProperties.getTimeoutSeconds()))
                .toFuture()
                .exceptionally(error -> {
                    log.warn("[{}] Compare API failed: {}", correlationId, error.getMessage());
                    return null;
                });
    }

    /**
     * Health check for GitHub API.
     */
    public boolean isHealthy() {
        try {
            return githubWebClient.get()
                    .uri("/user")
                    .retrieve()
                    .toBodilessEntity()
                    .timeout(Duration.ofSeconds(5))
                    .toFuture()
                    .thenApply(response -> response.getStatusCode().is2xxSuccessful())
                    .get();
        } catch (Exception e) {
            log.warn("GitHub API health check failed: {}", e.getMessage());
            return false;
        }
    }

    // DTOs for GitHub communication
    @lombok.Data
    @lombok.NoArgsConstructor
    @lombok.AllArgsConstructor
    @lombok.Builder
    public static class GitHubCommentRequestDTO {
        private String body;
    }

    @lombok.Data
    @lombok.NoArgsConstructor
    @lombok.AllArgsConstructor
    public static class GitHubCommentResponseDTO {
        private Long id;
        private String body;
        private String created_at;
        private String updated_at;
    }

    @lombok.Data
    @lombok.NoArgsConstructor
    @lombok.AllArgsConstructor
    public static class GitHubPrReviewResponseDTO {
        private Long id;
        private String body;
        private String state;
        private String commitId;
    }

    @lombok.Data
    @lombok.NoArgsConstructor
    @lombok.AllArgsConstructor
    @com.fasterxml.jackson.annotation.JsonIgnoreProperties(ignoreUnknown = true)
    public static class PullRequestInfo {
        private int number;
        private String title;
        private String state;
        @com.fasterxml.jackson.annotation.JsonProperty("html_url") private String htmlUrl;
        private BranchInfo head;
        private BranchInfo base;

        @lombok.Data
        @lombok.NoArgsConstructor
        @lombok.AllArgsConstructor
        @com.fasterxml.jackson.annotation.JsonIgnoreProperties(ignoreUnknown = true)
        public static class BranchInfo {
            private String ref;
            private String sha;
            private RepoInfo repo;
        }

        @lombok.Data
        @lombok.NoArgsConstructor
        @lombok.AllArgsConstructor
        @com.fasterxml.jackson.annotation.JsonIgnoreProperties(ignoreUnknown = true)
        public static class RepoInfo {
            @com.fasterxml.jackson.annotation.JsonProperty("full_name") private String fullName;
            private String name;
            private OwnerInfo owner;
        }

        @lombok.Data
        @lombok.NoArgsConstructor
        @lombok.AllArgsConstructor
        @com.fasterxml.jackson.annotation.JsonIgnoreProperties(ignoreUnknown = true)
        public static class OwnerInfo {
            private String login;
        }
    }
}
