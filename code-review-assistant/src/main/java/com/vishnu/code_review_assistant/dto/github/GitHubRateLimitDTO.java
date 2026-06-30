package com.vishnu.code_review_assistant.dto.github;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class GitHubRateLimitDTO {

    private int remaining;

    private int limit;

    private long resetEpoch;

    public boolean isExhausted() {
        return remaining <= 0;
    }

    public boolean isLow(int threshold) {
        return remaining < threshold;
    }
}
