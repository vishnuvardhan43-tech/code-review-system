package com.vishnu.code_review_assistant.github;

import com.vishnu.code_review_assistant.client.GitHubApiClient;
import com.vishnu.code_review_assistant.dto.GithubWebhookPayloadDTO;
import com.vishnu.code_review_assistant.dto.github.GitHubReviewRequestDTO;
import com.vishnu.code_review_assistant.dto.github.GitHubReviewThreadDTO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.concurrent.CompletableFuture;

@Slf4j
@Component
public class GitHubReviewBatchPublisher {

    private static final int MAX_COMMENTS_PER_BATCH = 50;

    private final GitHubApiClient gitHubApiClient;

    public GitHubReviewBatchPublisher(GitHubApiClient gitHubApiClient) {
        this.gitHubApiClient = gitHubApiClient;
    }

    public CompletableFuture<Long> publishReview(GithubWebhookPayloadDTO webhook,
                                                  String headSha,
                                                  String summaryBody,
                                                  List<GitHubReviewThreadDTO> comments,
                                                  String correlationId) {
        String[] repoParts = parseRepository(webhook.getRepository().getFullName());
        String owner = repoParts[0];
        String repo = repoParts[1];
        Integer prNumber = webhook.getPullRequest().getNumber();

        if (comments == null || comments.isEmpty()) {
            log.info("[{}] No inline comments — publishing summary only for {}/PR#{}",
                    correlationId, owner, repo, prNumber);
            return publishSummaryFallback(owner, repo, prNumber, summaryBody, correlationId);
        }

        boolean hasInlineComments = comments.stream()
                .anyMatch(c -> c.getBody() != null && !c.getBody().isBlank());

        if (!hasInlineComments) {
            return publishSummaryFallback(owner, repo, prNumber, summaryBody, correlationId);
        }

        if (comments.size() <= MAX_COMMENTS_PER_BATCH) {
            return publishSingleBatch(owner, repo, prNumber, headSha, summaryBody, comments, correlationId);
        }

        log.info("[{}] Splitting {} comments into batches of {}", correlationId,
                comments.size(), MAX_COMMENTS_PER_BATCH);
        return publishBatched(owner, repo, prNumber, headSha, summaryBody, comments, correlationId);
    }

    private CompletableFuture<Long> publishSingleBatch(String owner, String repo, Integer prNumber,
                                                        String headSha, String summaryBody,
                                                        List<GitHubReviewThreadDTO> comments,
                                                        String correlationId) {
        GitHubReviewRequestDTO request = GitHubReviewRequestDTO.builder()
                .commitId(headSha)
                .body(summaryBody)
                .event("COMMENT")
                .comments(comments)
                .build();

        log.info("[{}] Publishing PR review - {}/PR#{}, Comments: {}",
                correlationId, owner, repo, prNumber, comments.size());

        return gitHubApiClient.postPrReview(owner, repo, prNumber, request, correlationId)
                .thenApply(reviewId -> {
                    log.info("[{}] PR review published successfully - ReviewId: {}", correlationId, reviewId);
                    return reviewId;
                })
                .exceptionallyCompose(error -> {
                    log.warn("[{}] PR review publish failed, falling back to summary: {}",
                            correlationId, error.getMessage());
                    return publishSummaryFallback(owner, repo, prNumber, summaryBody, correlationId);
                });
    }

    private CompletableFuture<Long> publishBatched(String owner, String repo, Integer prNumber,
                                                    String headSha, String summaryBody,
                                                    List<GitHubReviewThreadDTO> comments,
                                                    String correlationId) {
        return publishFirstBatch(owner, repo, prNumber, headSha, summaryBody, comments, correlationId)
                .thenCompose(firstReviewId -> {
                    if (comments.size() <= MAX_COMMENTS_PER_BATCH) {
                        return CompletableFuture.completedFuture(firstReviewId);
                    }
                    return publishRemainingBatches(owner, repo, prNumber, headSha,
                            comments.subList(MAX_COMMENTS_PER_BATCH, comments.size()),
                            correlationId, firstReviewId);
                });
    }

    private CompletableFuture<Long> publishFirstBatch(String owner, String repo, Integer prNumber,
                                                       String headSha, String summaryBody,
                                                       List<GitHubReviewThreadDTO> allComments,
                                                       String correlationId) {
        List<GitHubReviewThreadDTO> firstBatch = allComments.subList(0,
                Math.min(MAX_COMMENTS_PER_BATCH, allComments.size()));

        GitHubReviewRequestDTO request = GitHubReviewRequestDTO.builder()
                .commitId(headSha)
                .body(summaryBody)
                .event("COMMENT")
                .comments(firstBatch)
                .build();

        log.info("[{}] Publishing batch 1 - {}/PR#{}, Comments: {}",
                correlationId, owner, repo, prNumber, firstBatch.size());

        return gitHubApiClient.postPrReview(owner, repo, prNumber, request, correlationId)
                .exceptionallyCompose(error -> {
                    log.warn("[{}] First batch failed, falling back to summary: {}",
                            correlationId, error.getMessage());
                    return publishSummaryFallback(owner, repo, prNumber, summaryBody, correlationId);
                });
    }

    private CompletableFuture<Long> publishRemainingBatches(String owner, String repo, Integer prNumber,
                                                             String headSha,
                                                             List<GitHubReviewThreadDTO> remainingComments,
                                                             String correlationId,
                                                             Long firstReviewId) {
        CompletableFuture<Long> result = CompletableFuture.completedFuture(firstReviewId);

        for (int i = 0; i < remainingComments.size(); i += MAX_COMMENTS_PER_BATCH) {
            int end = Math.min(i + MAX_COMMENTS_PER_BATCH, remainingComments.size());
            List<GitHubReviewThreadDTO> batch = remainingComments.subList(i, end);
            int batchNumber = (i / MAX_COMMENTS_PER_BATCH) + 2;

            result = result.thenCompose(prevId -> {
                String continuedBody = "## Additional findings (continued)\n\n_This is a supplementary batch._";
                GitHubReviewRequestDTO request = GitHubReviewRequestDTO.builder()
                        .commitId(headSha)
                        .body(continuedBody)
                        .event("COMMENT")
                        .comments(batch)
                        .build();

                log.info("[{}] Publishing batch {} - {}/PR#{}, Comments: {}",
                        correlationId, batchNumber, owner, repo, prNumber, batch.size());

                return gitHubApiClient.postPrReview(owner, repo, prNumber, request, correlationId)
                        .thenApply(newId -> {
                            log.info("[{}] Batch {} published - ReviewId: {}", correlationId, batchNumber, newId);
                            return firstReviewId;
                        })
                        .exceptionally(error -> {
                            log.warn("[{}] Batch {} failed, continuing with remaining: {}",
                                    correlationId, batchNumber, error.getMessage());
                            return firstReviewId;
                        });
            });
        }

        return result;
    }

    private CompletableFuture<Long> publishSummaryFallback(String owner, String repo, Integer prNumber,
                                                            String summaryBody, String correlationId) {
        log.info("[{}] Fallback to summary comment - {}/PR#{}", correlationId, owner, repo, prNumber);
        return gitHubApiClient.postReviewComment(owner, repo, prNumber, summaryBody, correlationId);
    }

    private String[] parseRepository(String fullName) {
        if (fullName == null || !fullName.contains("/")) {
            throw new IllegalArgumentException("Invalid repository format: " + fullName);
        }
        return fullName.split("/", 2);
    }
}
