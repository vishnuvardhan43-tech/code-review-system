package com.vishnu.code_review_assistant.service;

import com.vishnu.code_review_assistant.client.GitHubApiClient;
import com.vishnu.code_review_assistant.dto.CodeChangeDTO;
import com.vishnu.code_review_assistant.dto.GithubWebhookPayloadDTO;
import com.vishnu.code_review_assistant.github.IncrementalReviewService;
import com.vishnu.code_review_assistant.github.RepositoryContextService;
import com.vishnu.code_review_assistant.github.SyncContext;
import com.vishnu.code_review_assistant.util.DiffParser;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.concurrent.CompletableFuture;

@Slf4j
@Service
public class DiffExtractionService {

    private final GitHubApiClient gitHubApiClient;
    private final DiffParser diffParser;
    private final IncrementalReviewService incrementalReviewService;
    private final RepositoryContextService repositoryContextService;

    public DiffExtractionService(GitHubApiClient gitHubApiClient, DiffParser diffParser,
                                  IncrementalReviewService incrementalReviewService,
                                  RepositoryContextService repositoryContextService) {
        this.gitHubApiClient = gitHubApiClient;
        this.diffParser = diffParser;
        this.incrementalReviewService = incrementalReviewService;
        this.repositoryContextService = repositoryContextService;
    }

    public CompletableFuture<List<CodeChangeDTO>> extractDiff(GithubWebhookPayloadDTO webhook,
                                                               SyncContext syncContext,
                                                               String correlationId) {
        long startTime = System.currentTimeMillis();

        String[] repoParts = parseRepository(webhook.getRepository().getFullName());
        String owner = repoParts[0];
        String repo = repoParts[1];
        Integer prNumber = webhook.getPullRequest().getNumber();

        boolean isIncremental = syncContext != null && !syncContext.isFullReview()
                && syncContext.hasChanges();

        if (isIncremental) {
            log.info("[{}] Incremental diff - Repo: {}/{}, PR: {}, ChangedFiles: {}",
                    correlationId, owner, repo, prNumber, syncContext.getChangedFileCount());

            return gitHubApiClient.getCompareDiff(owner, repo,
                            syncContext.getOldHeadSha(), syncContext.getNewHeadSha(), correlationId)
                    .thenApply(rawDiff -> {
                        List<CodeChangeDTO> allChanges = diffParser.parse(rawDiff);
                        List<CodeChangeDTO> filtered = incrementalReviewService
                                .filterChanges(allChanges, syncContext, correlationId);
                        reportMetrics(startTime, allChanges, filtered);
                        return filtered;
                    });
        }

        log.info("[{}] Full diff extraction - Repo: {}/{}, PR: {}", correlationId, owner, repo, prNumber);

        String repoFullName = webhook.getRepository().getFullName();

        return gitHubApiClient.getPullRequestDiff(owner, repo, prNumber, correlationId)
                .thenApply(rawDiff -> {
                    List<CodeChangeDTO> allChanges = diffParser.parse(rawDiff);
                    List<CodeChangeDTO> filtered = repositoryContextService.filterIgnoredFiles(repoFullName, allChanges);
                    reportMetrics(startTime, allChanges, filtered);
                    return filtered;
                });
    }

    public CompletableFuture<List<CodeChangeDTO>> extractDiff(GithubWebhookPayloadDTO webhook,
                                                               String correlationId) {
        return extractDiff(webhook, null, correlationId);
    }

    public String[] parseRepository(String fullName) {
        if (fullName == null || !fullName.contains("/")) {
            throw new IllegalArgumentException("Invalid repository format: " + fullName);
        }
        return fullName.split("/", 2);
    }

    private void reportMetrics(long startTime, List<CodeChangeDTO> allChanges,
                                List<CodeChangeDTO> filteredChanges) {
        long duration = System.currentTimeMillis() - startTime;
        log.info("Diff extracted - Total files: {}, Analyzed files: {}, Additions: {}, Deletions: {}, Duration: {}ms",
                allChanges.size(),
                filteredChanges.size(),
                countAdditions(filteredChanges),
                countDeletions(filteredChanges),
                duration);
    }

    private int countAdditions(List<CodeChangeDTO> changes) {
        return changes.stream()
                .filter(c -> c.getAdditions() != null)
                .mapToInt(CodeChangeDTO::getAdditions)
                .sum();
    }

    private int countDeletions(List<CodeChangeDTO> changes) {
        return changes.stream()
                .filter(c -> c.getDeletions() != null)
                .mapToInt(CodeChangeDTO::getDeletions)
                .sum();
    }
}
