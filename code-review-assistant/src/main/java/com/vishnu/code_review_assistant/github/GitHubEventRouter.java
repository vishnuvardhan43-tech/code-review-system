package com.vishnu.code_review_assistant.github;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;

@Slf4j
@Component
public class GitHubEventRouter {

    private final Map<String, Map<String, RoutingDecision>> routingTable;

    public GitHubEventRouter() {
        this.routingTable = new HashMap<>();
        buildRoutingTable();
    }

    private void buildRoutingTable() {
        route("pull_request", "opened", RoutingDecision.FULL_REVIEW);
        route("pull_request", "synchronize", RoutingDecision.INCREMENTAL);
        route("pull_request", "reopened", RoutingDecision.FULL_REVIEW);
        route("pull_request", "ready_for_review", RoutingDecision.FULL_REVIEW);
        route("pull_request", "closed", RoutingDecision.CLOSE);
        route("pull_request", "edited", RoutingDecision.IGNORE);
        route("pull_request", "labeled", RoutingDecision.IGNORE);
        route("pull_request", "unlabeled", RoutingDecision.IGNORE);
        route("pull_request", "converted_to_draft", RoutingDecision.IGNORE);

        route("pull_request_review", "submitted", RoutingDecision.REVIEW_EVENT);
        route("pull_request_review", "edited", RoutingDecision.IGNORE);
        route("pull_request_review", "dismissed", RoutingDecision.IGNORE);
    }

    private void route(String eventType, String action, RoutingDecision decision) {
        routingTable.computeIfAbsent(eventType, k -> new HashMap<>())
                .put(action, decision);
    }

    public EventRoutingResult route(String eventType, String action) {
        if (action == null) {
            action = "default";
        }

        Map<String, RoutingDecision> actionMap = routingTable.get(eventType);
        if (actionMap == null) {
            log.debug("No routing entry for event type '{}'", eventType);
            return EventRoutingResult.unknown(eventType, action);
        }

        RoutingDecision decision = actionMap.get(action);
        if (decision == null) {
            log.debug("No routing entry for {}/{}", eventType, action);
            return EventRoutingResult.unknown(eventType, action);
        }

        log.debug("Routed event: {}/{} → {}", eventType, action, decision);

        return switch (decision) {
            case FULL_REVIEW -> EventRoutingResult.fullReview(eventType, action);
            case INCREMENTAL -> EventRoutingResult.incremental(eventType, action);
            case CLOSE -> EventRoutingResult.close(eventType, action);
            case REVIEW_EVENT -> EventRoutingResult.reviewEvent(eventType, action);
            case IGNORE -> EventRoutingResult.ignore(eventType, action, "Low-value event filtered");
            default -> EventRoutingResult.unknown(eventType, action);
        };
    }
}
