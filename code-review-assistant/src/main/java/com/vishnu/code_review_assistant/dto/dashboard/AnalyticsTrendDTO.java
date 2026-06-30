package com.vishnu.code_review_assistant.dto.dashboard;

import java.util.List;

public record AnalyticsTrendDTO(
        List<TimeSeriesPoint> reviewVolume,
        List<TimeSeriesPoint> latencyTrend,
        List<TimeSeriesPoint> tokenUsageTrend,
        List<TimeSeriesPoint> successRateTrend,
        String interval
) {
    public record TimeSeriesPoint(
            String period,
            long value
    ) {
        public static TimeSeriesPoint of(String period, long value) {
            return new TimeSeriesPoint(period, value);
        }
    }
}
