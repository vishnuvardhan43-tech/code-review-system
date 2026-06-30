package com.vishnu.code_review_assistant.github;

import com.vishnu.code_review_assistant.client.GitHubApiClient;
import com.vishnu.code_review_assistant.entity.CodeReviewTask;
import com.vishnu.code_review_assistant.entity.ReviewStatus;
import com.vishnu.code_review_assistant.repository.CodeReviewTaskRepository;
import com.vishnu.code_review_assistant.util.DiffParser;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;

@Slf4j
@Component
public class PullRequestSyncService {

    private final CodeReviewTaskRepository taskRepository;
    private final GitHubApiClient gitHubApiClient;
    private final DiffParser diffParser;

    public PullRequestSyncService(CodeReviewTaskRepository taskRepository,
                                  GitHubApiClient gitHubApiClient,
                                  DiffParser diffParser) {
        this.taskRepository = taskRepository;
        this.gitHubApiClient = gitHubApiClient;
        this.diffParser = diffParser;
    }

    public CompletableFuture<SyncContext> resolveSyncContext(String repository, Integer prNumber,
                                                              String newHeadSha, String newBaseSha,
                                                              String owner, String repo,
                                                              String correlationId) {
        var previousTask = taskRepository
                .findTopByRepositoryAndPrNumberOrderByCreatedAtDesc(repository, prNumber);

        if (previousTask.isEmpty()) {
            log.info("[{}] No previous review found for {}/PR#{} — full review",
                    correlationId, repository, prNumber);
            return CompletableFuture.completedFuture(
                    SyncContext.fullReview(repository, prNumber, newHeadSha, newBaseSha));
        }

        CodeReviewTask prev = previousTask.get();
        String oldHeadSha = prev.getHeadSha();

        if (oldHeadSha == null || oldHeadSha.equals(newHeadSha)) {
            log.warn("[{}] SHA unchanged for {}/PR#{} — {}",
                    correlationId, repository, prNumber,
                    oldHeadSha == null ? "no previous SHA" : "duplicate SHA");
            return CompletableFuture.completedFuture(
                    SyncContext.fullReview(repository, prNumber, newHeadSha, newBaseSha));
        }

        log.info("[{}] SHA changed for {}/PR#{}: {} -> {}",
                correlationId, repository, prNumber, oldHeadSha, newHeadSha);

        return fetchChangedFiles(owner, repo, oldHeadSha, newHeadSha, correlationId)
                .thenApply(changedFiles -> {
                    log.info("[{}] Delta detected - Files changed: {}",
                            correlationId, changedFiles.size());

                    return SyncContext.incremental(repository, prNumber,
                            oldHeadSha, newHeadSha,
                            prev.getBaseSha(), newBaseSha,
                            prev.getId(), changedFiles);
                })
                .exceptionally(error -> {
                    log.warn("[{}] Compare API failed, falling back to full review: {}",
                            correlationId, error.getMessage());
                    return SyncContext.fullReview(repository, prNumber, newHeadSha, newBaseSha);
                });
    }

    private CompletableFuture<Set<String>> fetchChangedFiles(String owner, String repo,
                                                              String baseSha, String headSha,
                                                              String correlationId) {
        return gitHubApiClient.getCompareDiff(owner, repo, baseSha, headSha, correlationId)
                .thenApply(diff -> {
                    if (diff == null || diff.isBlank()) {
                        log.warn("[{}] Empty compare diff — falling back", correlationId);
                        return null;
                    }
                    return diffParser.parse(diff).stream()
                            .map(change -> change.getFilePath())
                            .collect(Collectors.toSet());
                });
    }
}
