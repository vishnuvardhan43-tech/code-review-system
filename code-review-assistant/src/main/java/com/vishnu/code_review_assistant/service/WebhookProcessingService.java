package com.vishnu.code_review_assistant.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.vishnu.code_review_assistant.dto.GithubWebhookPayloadDTO;
import com.vishnu.code_review_assistant.dto.github.PullRequestReviewEventDTO;
import com.vishnu.code_review_assistant.entity.CodeReviewTask;
import com.vishnu.code_review_assistant.entity.ReviewStatus;
import com.vishnu.code_review_assistant.entity.WebhookEventStatus;
import com.vishnu.code_review_assistant.entity.WebhookEventTracker;
import com.vishnu.code_review_assistant.exception.WebhookException;
import com.vishnu.code_review_assistant.github.PullRequestSyncService;
import com.vishnu.code_review_assistant.github.RepositoryContextService;
import com.vishnu.code_review_assistant.github.RoutingDecision;
import com.vishnu.code_review_assistant.repository.CodeReviewTaskRepository;
import com.vishnu.code_review_assistant.repository.WebhookEventTrackerRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * Webhook processing service.
 * Orchestrates async code review analysis pipeline.
 * 
 * Entry point: WebhookController calls processWebhookAsync()
 * 
 * Pipeline flow:
 * 1. Parse GitHub webhook payload
 * 2. Create CodeReviewTask with RECEIVED status
 * 3. Return task ID to webhook (async processing starts in background)
 * 4. Async chain:
 *    - Extract code diff
 *    - Analyze with Ollama
 *    - Generate review
 *    - Post to GitHub
 *    - Update task status to COMPLETED/FAILED
 */
@Slf4j
@Service
public class WebhookProcessingService {
    
    private final CodeReviewTaskRepository codeReviewTaskRepository;
    private final WebhookEventTrackerRepository webhookEventTrackerRepository;
    private final PipelineCoordinator pipelineCoordinator;
    private final PullRequestSyncService pullRequestSyncService;
    private final RepositoryContextService repositoryContextService;
    private final ObjectMapper objectMapper;

    public WebhookProcessingService(CodeReviewTaskRepository codeReviewTaskRepository,
                                    WebhookEventTrackerRepository webhookEventTrackerRepository,
                                    PipelineCoordinator pipelineCoordinator,
                                    PullRequestSyncService pullRequestSyncService,
                                    RepositoryContextService repositoryContextService,
                                    ObjectMapper objectMapper) {
        this.codeReviewTaskRepository = codeReviewTaskRepository;
        this.webhookEventTrackerRepository = webhookEventTrackerRepository;
        this.pipelineCoordinator = pipelineCoordinator;
        this.pullRequestSyncService = pullRequestSyncService;
        this.repositoryContextService = repositoryContextService;
        this.objectMapper = objectMapper;
    }

    /**
     * Process GitHub webhook asynchronously.
     *
     * SYNCHRONOUS phase (< 2 seconds):
     * 1. Validate and parse payload
     * 2. Check for duplicate processing (by webhookEventId)
     * 3. Route by decision: CLOSE → handleCloseEvent, INCREMENTAL → SHA check + stale invalidation
     * 4. Create CodeReviewTask with RECEIVED status
     * 5. Return task ID
     *
     * Then async processing starts immediately.
     */
    @Transactional
    public String processWebhookAsync(String rawPayload, String eventType, String deliveryId,
                                       String correlationId, RoutingDecision decision) {
        try {
            log.info("[{}] Starting webhook processing - EventType: {}, DeliveryId: {}, Decision: {}",
                    correlationId, eventType, deliveryId, decision);

            GithubWebhookPayloadDTO webhook = objectMapper.readValue(rawPayload, GithubWebhookPayloadDTO.class);
            webhook.setEventType(eventType);
            webhook.setDeliveryId(deliveryId);

            if (webhook.getPullRequest() == null || webhook.getPullRequest().getNumber() == null) {
                throw new WebhookException("Invalid webhook payload: PR details missing", deliveryId, "PR number missing");
            }
            if (webhook.getRepository() == null || webhook.getRepository().getFullName() == null) {
                throw new WebhookException("Invalid webhook payload: Repository missing", deliveryId, "Repository name missing");
            }

            String resolvedTaskId = resolveIdempotentDelivery(deliveryId, correlationId);
            if (resolvedTaskId != null) {
                return resolvedTaskId;
            }

            WebhookEventTracker tracker = WebhookEventTracker.builder()
                    .id(UUID.randomUUID().toString())
                    .deliveryId(deliveryId)
                    .eventType(eventType)
                    .action(webhook.getAction())
                    .repository(webhook.getRepository().getFullName())
                    .prNumber(webhook.getPullRequest().getNumber())
                    .status(WebhookEventStatus.RECEIVED)
                    .receivedAt(LocalDateTime.now())
                    .build();
            webhookEventTrackerRepository.save(tracker);

            // Branch policy check: skip non-feature branches
            String branch = webhook.getPullRequest().getHead().getRef();
            if (repositoryContextService.shouldSkipBranch(webhook.getRepository().getFullName(), branch)) {
                log.info("[{}] Branch '{}' skipped by repository policy", correlationId, branch);
                tracker.setStatus(WebhookEventStatus.IGNORED);
                webhookEventTrackerRepository.save(tracker);
                return "SKIPPED_" + branch;
            }

            // Route-specific handling
            if (decision == RoutingDecision.CLOSE) {
                return handleCloseEvent(webhook, tracker, correlationId);
            }

            String taskId = createAndLaunchTask(webhook, tracker, decision, correlationId);
            return taskId;

        } catch (Exception e) {
            log.error("[{}] Error processing webhook - DeliveryId: {}", correlationId, deliveryId, e);
            if (e instanceof WebhookException) {
                throw (WebhookException) e;
            }
            throw new WebhookException("Error processing webhook: " + e.getMessage(), deliveryId, "Payload parsing error");
        }
    }

    private String createAndLaunchTask(GithubWebhookPayloadDTO webhook,
                                        WebhookEventTracker tracker,
                                        RoutingDecision decision, String correlationId) {
        var pr = webhook.getPullRequest();
        String repo = webhook.getRepository().getFullName();

        // Check for existing task with same head SHA (e.g., reopened PR, same commit)
        var existingTask = codeReviewTaskRepository
                .findByRepositoryAndPrNumberAndHeadSha(repo, pr.getNumber(), pr.getHead().getSha());
        if (existingTask.isPresent()) {
            CodeReviewTask oldTask = existingTask.get();
            log.info("[{}] Re-using existing task for same head SHA - TaskId: {}, SHA: {}",
                    correlationId, oldTask.getId(), pr.getHead().getSha());
            oldTask.setStatus(ReviewStatus.RECEIVED);
            oldTask.setUpdatedAt(LocalDateTime.now());
            codeReviewTaskRepository.save(oldTask);

            tracker.setTaskId(oldTask.getId());
            tracker.setStatus(WebhookEventStatus.PROCESSING);
            webhookEventTrackerRepository.save(tracker);

            triggerAsyncAnalysis(oldTask.getId(), webhook, correlationId);
            return oldTask.getId();
        }

        CodeReviewTask task = CodeReviewTask.builder()
                .id(UUID.randomUUID().toString())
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

        CodeReviewTask savedTask = codeReviewTaskRepository.save(task);

        tracker.setTaskId(savedTask.getId());
        tracker.setStatus(WebhookEventStatus.PROCESSING);
        webhookEventTrackerRepository.save(tracker);

        log.info("[{}] Task created - TaskId: {}, Repository: {}, PR: {}",
                correlationId, savedTask.getId(), savedTask.getRepository(), savedTask.getPrNumber());

        if (decision == RoutingDecision.INCREMENTAL) {
            invalidateStaleReviews(webhook, correlationId);
            triggerIncrementalAnalysis(savedTask.getId(), webhook, correlationId);
        } else {
            triggerAsyncAnalysis(savedTask.getId(), webhook, correlationId);
        }

        return savedTask.getId();
    }

    /**
     * Resolve idempotent delivery: check if this delivery ID was already processed.
     * Returns existing task ID if duplicate, null if this is a new delivery.
     */
    private String resolveIdempotentDelivery(String deliveryId, String correlationId) {
        var existing = webhookEventTrackerRepository.findByDeliveryId(deliveryId);
        if (existing.isEmpty()) {
            return null;
        }

        WebhookEventTracker tracker = existing.get();
        String taskId = tracker.getTaskId();

        switch (tracker.getStatus()) {
            case COMPLETED:
            case IGNORED:
                log.info("[{}] Idempotent delivery detected - DeliveryId: {}, TaskId: {}, Status: {}",
                        correlationId, deliveryId, taskId, tracker.getStatus());
                return taskId;

            case PROCESSING:
                log.warn("[{}] Duplicate delivery while processing - DeliveryId: {}, TaskId: {}",
                        correlationId, deliveryId, taskId);
                return taskId;

            case FAILED:
                log.info("[{}] Retry of failed delivery - DeliveryId: {}, TaskId: {}, RetryCount: {}",
                        correlationId, deliveryId, taskId, tracker.getRetryCount());
                return taskId;

            case RECEIVED:
                log.warn("[{}] Duplicate delivery while in received state - DeliveryId: {}, TaskId: {}",
                        correlationId, deliveryId, taskId);
                return taskId;

            default:
                log.warn("[{}] Unknown tracker status for DeliveryId: {}", correlationId, deliveryId);
                return taskId;
        }
    }

    /**
     * Trigger async analysis pipeline via PipelineCoordinator.
     * Runs in background thread pool (codeReviewAsyncExecutor).
     */
    @Async("codeReviewAsyncExecutor")
    protected void triggerAsyncAnalysis(String taskId, GithubWebhookPayloadDTO webhook, String correlationId) {
        log.info("[{}] Async analysis triggered - TaskId: {}", correlationId, taskId);

        pipelineCoordinator.execute(taskId, webhook, correlationId)
                .whenComplete((result, error) -> {
                    if (error != null) {
                        log.error("[{}] Pipeline chain completed with error - TaskId: {}", correlationId, taskId, error);
                    } else {
                        log.info("[{}] Pipeline chain completed successfully - TaskId: {}", correlationId, taskId);
                    }
                });
    }

    /**
     * Trigger incremental analysis with SHA delta detection.
     * Resolves SyncContext via PullRequestSyncService, then executes pipeline.
     */
    @Async("codeReviewAsyncExecutor")
    protected void triggerIncrementalAnalysis(String taskId, GithubWebhookPayloadDTO webhook,
                                                String correlationId) {
        String repo = webhook.getRepository().getFullName();
        String[] parts = repo.split("/", 2);
        String owner = parts[0];
        String repoName = parts[1];
        Integer prNumber = webhook.getPullRequest().getNumber();
        String newHeadSha = webhook.getPullRequest().getHead().getSha();
        String newBaseSha = webhook.getPullRequest().getBase().getSha();

        log.info("[{}] Incremental analysis - TaskId: {}, Repo: {}, PR: {}",
                correlationId, taskId, repo, prNumber);

        pullRequestSyncService.resolveSyncContext(repo, prNumber, newHeadSha, newBaseSha,
                        owner, repoName, correlationId)
                .thenCompose(syncContext -> pipelineCoordinator.execute(
                        taskId, webhook, syncContext, correlationId))
                .whenComplete((result, error) -> {
                    if (error != null) {
                        log.error("[{}] Incremental pipeline failed - TaskId: {}", correlationId, taskId, error);
                    } else {
                        log.info("[{}] Incremental pipeline completed - TaskId: {}", correlationId, taskId);
                    }
                });
    }

    /**
     * Handle PR close event: mark active tasks as SUPERSEDED, store as CLOSE routing.
     * No AI analysis needed.
     */
    private String handleCloseEvent(GithubWebhookPayloadDTO webhook,
                                     WebhookEventTracker tracker, String correlationId) {
        String repo = webhook.getRepository().getFullName();
        Integer prNumber = webhook.getPullRequest().getNumber();

        List<CodeReviewTask> activeTasks = codeReviewTaskRepository
                .findActiveTasksByRepositoryAndPrNumber(repo, prNumber);

        for (CodeReviewTask activeTask : activeTasks) {
            activeTask.setStatus(ReviewStatus.SUPERSEDED);
            codeReviewTaskRepository.save(activeTask);
            log.info("[{}] Task SUPERSEDED due to PR close - TaskId: {}", correlationId, activeTask.getId());
        }

        tracker.setStatus(WebhookEventStatus.COMPLETED);
        webhookEventTrackerRepository.save(tracker);

        log.info("[{}] PR close processed - Repository: {}, PR: {}, SupersededTasks: {}",
                correlationId, repo, prNumber, activeTasks.size());

        return "CLOSED_" + prNumber;
    }

    /**
     * Invalidate stale reviews for synchronize events.
     * Marks all non-terminal tasks for this PR as SUPERSEDED
     * when a new head SHA is pushed.
     */
    private void invalidateStaleReviews(GithubWebhookPayloadDTO webhook, String correlationId) {
        String repo = webhook.getRepository().getFullName();
        Integer prNumber = webhook.getPullRequest().getNumber();
        String newHeadSha = webhook.getPullRequest().getHead().getSha();

        var existingTask = codeReviewTaskRepository
                .findByRepositoryAndPrNumberAndHeadSha(repo, prNumber, newHeadSha);

        if (existingTask.isPresent()) {
            log.warn("[{}] Duplicate synchronize detected - same SHA: {} for {}/PR#{}",
                    correlationId, newHeadSha, repo, prNumber);
            return;
        }

        List<CodeReviewTask> activeTasks = codeReviewTaskRepository
                .findActiveTasksByRepositoryAndPrNumber(repo, prNumber);

        for (CodeReviewTask activeTask : activeTasks) {
            activeTask.setStatus(ReviewStatus.SUPERSEDED);
            codeReviewTaskRepository.save(activeTask);
            log.info("[{}] Task SUPERSEDED by new push - TaskId: {}, OldSHA: {}, NewSHA: {}",
                    correlationId, activeTask.getId(), activeTask.getHeadSha(), newHeadSha);
        }

        log.info("[{}] Stale reviews invalidated - Repository: {}, PR: {}, Count: {}",
                correlationId, repo, prNumber, activeTasks.size());
    }

    /**
     * Handle pull_request_review events (log + persist, no AI).
     * Prevents recursive AI analysis loops on its own review comments.
     */
    @Transactional
    public void handleReviewEvent(String rawPayload, String eventType,
                                   String deliveryId, String correlationId) {
        try {
            PullRequestReviewEventDTO reviewEvent = objectMapper.readValue(rawPayload, PullRequestReviewEventDTO.class);

            log.info("[{}] Review event recorded - Action: {}, ReviewId: {}, State: {}, PR: #{}",
                    correlationId,
                    reviewEvent.getAction(),
                    reviewEvent.getReview() != null ? reviewEvent.getReview().getId() : null,
                    reviewEvent.getReview() != null ? reviewEvent.getReview().getState() : null,
                    reviewEvent.getPullRequest() != null ? reviewEvent.getPullRequest().getNumber() : null);

            WebhookEventTracker tracker = WebhookEventTracker.builder()
                    .id(UUID.randomUUID().toString())
                    .deliveryId(deliveryId)
                    .eventType(eventType)
                    .action(reviewEvent.getAction())
                    .repository(reviewEvent.getRepository() != null ? reviewEvent.getRepository().getFullName() : null)
                    .prNumber(reviewEvent.getPullRequest() != null ? reviewEvent.getPullRequest().getNumber() : null)
                    .status(WebhookEventStatus.IGNORED)
                    .receivedAt(LocalDateTime.now())
                    .build();
            webhookEventTrackerRepository.save(tracker);

        } catch (Exception e) {
            log.warn("[{}] Failed to process review event - DeliveryId: {}", correlationId, deliveryId, e);
        }
    }

    /**
     * Get task status for polling.
     */
    @Transactional(readOnly = true)
    public CodeReviewTask getTaskStatus(String taskId) {
        return codeReviewTaskRepository.findById(taskId)
                .orElseThrow(() -> new WebhookException("Task not found: " + taskId));
    }
}
