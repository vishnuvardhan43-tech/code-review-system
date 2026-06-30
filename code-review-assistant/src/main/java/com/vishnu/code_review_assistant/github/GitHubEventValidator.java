package com.vishnu.code_review_assistant.github;

import com.vishnu.code_review_assistant.dto.GithubWebhookPayloadDTO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

@Slf4j
@Component
public class GitHubEventValidator {

    public boolean isValidPullRequestEvent(GithubWebhookPayloadDTO payload) {
        if (payload.getPullRequest() == null || payload.getPullRequest().getNumber() == null) {
            log.warn("Invalid webhook payload: PR details missing");
            return false;
        }

        if (payload.getRepository() == null || payload.getRepository().getFullName() == null) {
            log.warn("Invalid webhook payload: Repository missing");
            return false;
        }

        return true;
    }

    public boolean isLowValueEvent(String eventType, String action) {
        return switch (eventType) {
            case "pull_request" -> isLowValuePrAction(action);
            case "pull_request_review" -> "edited".equals(action) || "dismissed".equals(action);
            default -> false;
        };
    }

    private boolean isLowValuePrAction(String action) {
        return "edited".equals(action)
                || "labeled".equals(action)
                || "unlabeled".equals(action)
                || "converted_to_draft".equals(action);
    }

    public boolean shouldTrackMetrics(RoutingDecision decision) {
        return switch (decision) {
            case FULL_REVIEW, INCREMENTAL, CLOSE, REVIEW_EVENT -> true;
            default -> false;
        };
    }
}
