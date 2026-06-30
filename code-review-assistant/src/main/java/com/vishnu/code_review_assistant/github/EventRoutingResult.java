package com.vishnu.code_review_assistant.github;

public class EventRoutingResult {

    private final RoutingDecision decision;
    private final String reason;
    private final String eventType;
    private final String action;

    public EventRoutingResult(RoutingDecision decision, String reason, String eventType, String action) {
        this.decision = decision;
        this.reason = reason;
        this.eventType = eventType;
        this.action = action;
    }

    public static EventRoutingResult fullReview(String eventType, String action) {
        return new EventRoutingResult(RoutingDecision.FULL_REVIEW, "Full code review requested", eventType, action);
    }

    public static EventRoutingResult incremental(String eventType, String action) {
        return new EventRoutingResult(RoutingDecision.INCREMENTAL, "Incremental review for synchronize event", eventType, action);
    }

    public static EventRoutingResult close(String eventType, String action) {
        return new EventRoutingResult(RoutingDecision.CLOSE, "PR closed — storing vector memory", eventType, action);
    }

    public static EventRoutingResult reviewEvent(String eventType, String action) {
        return new EventRoutingResult(RoutingDecision.REVIEW_EVENT, "Review event logged — no AI processing", eventType, action);
    }

    public static EventRoutingResult ignore(String eventType, String action, String reason) {
        return new EventRoutingResult(RoutingDecision.IGNORE, reason, eventType, action);
    }

    public static EventRoutingResult unknown(String eventType, String action) {
        return new EventRoutingResult(RoutingDecision.UNKNOWN_EVENT, "Unrecognized event type/action", eventType, action);
    }

    public RoutingDecision getDecision() {
        return decision;
    }

    public String getReason() {
        return reason;
    }

    public String getEventType() {
        return eventType;
    }

    public String getAction() {
        return action;
    }

    public boolean shouldProcess() {
        return decision == RoutingDecision.FULL_REVIEW
                || decision == RoutingDecision.INCREMENTAL
                || decision == RoutingDecision.CLOSE;
    }

    public boolean shouldLog() {
        return decision != RoutingDecision.IGNORE;
    }
}
