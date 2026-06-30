package com.vishnu.code_review_assistant.service;

import com.vishnu.code_review_assistant.client.GitHubApiClient;
import com.vishnu.code_review_assistant.dto.GithubWebhookPayloadDTO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.concurrent.CompletableFuture;

@Slf4j
@Service
public class GitHubPublishingService {

    private final GitHubApiClient gitHubApiClient;

    public GitHubPublishingService(GitHubApiClient gitHubApiClient) {
        this.gitHubApiClient = gitHubApiClient;
    }

    public CompletableFuture<Long> publishReview(GithubWebhookPayloadDTO webhook,
                                                  String reviewComment,
                                                  String correlationId) {
        long startTime = System.currentTimeMillis();

        String[] repoParts = parseRepository(webhook.getRepository().getFullName());
        String owner = repoParts[0];
        String repo = repoParts[1];
        Integer prNumber = webhook.getPullRequest().getNumber();

        log.info("[{}] Publishing review - Repo: {}/{}, PR: {}, CommentLength: {}",
                correlationId, owner, repo, prNumber, reviewComment.length());

        return gitHubApiClient.postReviewComment(owner, repo, prNumber, reviewComment, correlationId)
                .thenApply(commentId -> {
                    long duration = System.currentTimeMillis() - startTime;
                    log.info("[{}] Review published - CommentId: {}, Duration: {}ms",
                            correlationId, commentId, duration);
                    return commentId;
                });
    }

    private String[] parseRepository(String fullName) {
        if (fullName == null || !fullName.contains("/")) {
            throw new IllegalArgumentException("Invalid repository format: " + fullName);
        }
        return fullName.split("/", 2);
    }
}
