package com.vishnu.code_review_assistant.dto.dashboard;

import java.util.Map;

public record MonitoringPipelineDTO(
        long totalTasks,
        long completedTasks,
        long failedTasks,
        long inProgressTasks,
        long pendingTasks,
        long staleTasks,
        long retriedTasks,
        double avgRetryCount,
        Map<String, Long> statusDistribution,
        PipelineHealth health
) {
    public record PipelineHealth(
            String overall,
            double completionRate,
            double failureRate,
            double retryRate,
            long totalRetries
    ) {}
}
