package com.vishnu.code_review_assistant.dto.dashboard;

import java.util.List;

public record MonitoringWebhookDTO(
        long totalEvents,
        long completedEvents,
        long failedEvents,
        long ignoredEvents,
        long processingEvents,
        List<EventTypeCount> byEventType,
        List<EventTypeCount> byAction,
        WebhookHealth health
) {
    public record EventTypeCount(String type, long count) {}
    public record WebhookHealth(String status, double successRate, long lastEventMinutesAgo) {}
}
