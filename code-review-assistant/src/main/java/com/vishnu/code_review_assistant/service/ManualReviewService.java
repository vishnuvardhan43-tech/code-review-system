package com.vishnu.code_review_assistant.service;

import com.vishnu.code_review_assistant.client.GitHubApiClient;
import com.vishnu.code_review_assistant.dto.GithubWebhookPayloadDTO;
import com.vishnu.code_review_assistant.dto.TriggerReviewResponse;
import com.vishnu.code_review_assistant.entity.CodeReviewTask;
import com.vishnu.code_review_assistant.entity.ReviewStatus;
import com.vishnu.code_review_assistant.exception.GitHubException;
import com.vishnu.code_review_assistant.repository.CodeReviewTaskRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Slf4j
@Service
public class ManualReviewService {

    private static final Pattern PR_URL_PATTERN =
            Pattern.compile("^https?://github\\.com/([^/]+)/([^/]+)/pull/(\\d+).*$");

    private final GitHubApiClient gitHubApiClient;
    private final PipelineCoordinator pipelineCoordinator;
    private final CodeReviewTaskRepository taskRepository;

    public ManualReviewService(GitHubApiClient gitHubApiClient,
                                PipelineCoordinator pipelineCoordinator,
                                CodeReviewTaskRepository taskRepository) {
        this.gitHubApiClient = gitHubApiClient;
        this.pipelineCoordinator = pipelineCoordinator;
        this.taskRepository = taskRepository;
    }

    public TriggerReviewResponse triggerReview(String prUrl) {
        String correlationId = UUID.randomUUID().toString();
        log.info("[{}] Manual review triggered - URL: {}", correlationId, prUrl);

        String[] parts = parsePrUrl(prUrl);
        String owner = parts[0];
        String repo = parts[1];
        int prNumber = Integer.parseInt(parts[2]);

        GitHubApiClient.PullRequestInfo prInfo = gitHubApiClient
                .getPullRequestInfo(owner, repo, prNumber, correlationId)
                .join();

        if (!"open".equals(prInfo.getState())) {
            throw new GitHubException("PR #" + prNumber + " is not open (state: " + prInfo.getState() + ")");
        }

        String repoFullName = prInfo.getBase().getRepo().getFullName();
        String repoName = prInfo.getBase().getRepo().getName();
        String repoOwner = prInfo.getBase().getRepo().getOwner().getLogin();

        GithubWebhookPayloadDTO webhook = buildWebhookPayload(prInfo, repoFullName, repoName, repoOwner);

        String taskId = createTask(webhook, correlationId);

        pipelineCoordinator.execute(taskId, webhook, correlationId)
                .whenComplete((result, error) -> {
                    if (error != null) {
                        log.error("[{}] Manual pipeline failed - TaskId: {}", correlationId, taskId, error);
                    } else {
                        log.info("[{}] Manual pipeline completed - TaskId: {}", correlationId, taskId);
                    }
                });

        log.info("[{}] Manual review task created - TaskId: {}, Repo: {}, PR: {}",
                correlationId, taskId, repoFullName, prNumber);

        return TriggerReviewResponse.builder()
                .taskId(taskId)
                .status(ReviewStatus.RECEIVED.name())
                .message("Review triggered successfully")
                .repository(repoFullName)
                .prNumber(prNumber)
                .build();
    }

    private String[] parsePrUrl(String url) {
        if (url == null || url.isBlank()) {
            throw new IllegalArgumentException("PR URL must not be empty");
        }
        Matcher matcher = PR_URL_PATTERN.matcher(url.trim());
        if (!matcher.matches()) {
            throw new IllegalArgumentException(
                    "Invalid GitHub PR URL. Expected format: https://github.com/owner/repo/pull/123");
        }
        return new String[]{matcher.group(1), matcher.group(2), matcher.group(3)};
    }

    private GithubWebhookPayloadDTO buildWebhookPayload(GitHubApiClient.PullRequestInfo prInfo,
                                                         String repoFullName, String repoName,
                                                         String repoOwner) {
        GithubWebhookPayloadDTO.PullRequestDTO.BranchDTO headBranch =
                GithubWebhookPayloadDTO.PullRequestDTO.BranchDTO.builder()
                        .ref(prInfo.getHead().getRef())
                        .sha(prInfo.getHead().getSha())
                        .build();

        GithubWebhookPayloadDTO.PullRequestDTO.BranchDTO baseBranch =
                GithubWebhookPayloadDTO.PullRequestDTO.BranchDTO.builder()
                        .ref(prInfo.getBase().getRef())
                        .sha(prInfo.getBase().getSha())
                        .build();

        GithubWebhookPayloadDTO.PullRequestDTO pullRequest =
                GithubWebhookPayloadDTO.PullRequestDTO.builder()
                        .number(prInfo.getNumber())
                        .title(prInfo.getTitle())
                        .head(headBranch)
                        .base(baseBranch)
                        .state(prInfo.getState())
                        .htmlUrl(prInfo.getHtmlUrl())
                        .build();

        GithubWebhookPayloadDTO.RepositoryDTO.OwnerDTO owner =
                GithubWebhookPayloadDTO.RepositoryDTO.OwnerDTO.builder()
                        .login(repoOwner)
                        .build();

        GithubWebhookPayloadDTO.RepositoryDTO repository =
                GithubWebhookPayloadDTO.RepositoryDTO.builder()
                        .fullName(repoFullName)
                        .name(repoName)
                        .owner(owner)
                        .build();

        GithubWebhookPayloadDTO webhook = new GithubWebhookPayloadDTO();
        webhook.setAction("opened");
        webhook.setPullRequest(pullRequest);
        webhook.setRepository(repository);
        webhook.setEventType("pull_request");
        webhook.setDeliveryId("manual-" + UUID.randomUUID());

        return webhook;
    }

    @Transactional
    protected String createTask(GithubWebhookPayloadDTO webhook, String correlationId) {
        String taskId = UUID.randomUUID().toString();
        var pr = webhook.getPullRequest();
        String repo = webhook.getRepository().getFullName();

        CodeReviewTask task = CodeReviewTask.builder()
                .id(taskId)
                .webhookEventId(webhook.getDeliveryId())
                .prNumber(pr.getNumber())
                .repository(repo)
                .branch(pr.getHead().getRef())
                .headSha(pr.getHead().getSha())
                .baseSha(pr.getBase().getSha())
                .baseRef(pr.getBase().getRef())
                .prTitle(pr.getTitle())
                .status(ReviewStatus.RECEIVED)
                .codeDiff("")
                .retryCount(0)
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();

        taskRepository.save(task);
        log.info("[{}] Manual review task saved - TaskId: {}, Repo: {}, PR: {}",
                correlationId, taskId, repo, pr.getNumber());

        return taskId;
    }
}
