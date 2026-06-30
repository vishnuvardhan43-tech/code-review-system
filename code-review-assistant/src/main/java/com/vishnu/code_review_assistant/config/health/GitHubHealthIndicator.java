package com.vishnu.code_review_assistant.config.health;

import com.vishnu.code_review_assistant.client.GitHubApiClient;
import com.vishnu.code_review_assistant.config.GitHubProperties;
import org.springframework.boot.actuate.health.Health;
import org.springframework.boot.actuate.health.HealthIndicator;
import org.springframework.stereotype.Component;

@Component
public class GitHubHealthIndicator implements HealthIndicator {

    private final GitHubApiClient gitHubApiClient;
    private final GitHubProperties gitHubProperties;

    public GitHubHealthIndicator(GitHubApiClient gitHubApiClient, GitHubProperties gitHubProperties) {
        this.gitHubApiClient = gitHubApiClient;
        this.gitHubProperties = gitHubProperties;
    }

    @Override
    public Health health() {
        if (gitHubProperties.getToken() == null || gitHubProperties.getToken().isBlank()) {
            return Health.status("DISABLED")
                    .withDetail("error", "GitHub token not configured")
                    .build();
        }

        if (gitHubApiClient.isHealthy()) {
            return Health.up()
                    .withDetail("apiBaseUrl", gitHubProperties.getApiBaseUrl())
                    .withDetail("rateLimitHandling", gitHubProperties.isEnableRateLimitHandling())
                    .build();
        }

        return Health.down()
                .withDetail("apiBaseUrl", gitHubProperties.getApiBaseUrl())
                .withDetail("error", "GitHub API not reachable — check token and network")
                .build();
    }
}
