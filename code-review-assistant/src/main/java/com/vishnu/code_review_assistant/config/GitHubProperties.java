package com.vishnu.code_review_assistant.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;
import lombok.Data;

/**
 * Configuration properties for GitHub API integration.
 * Loaded from application.yml: integration.github.*
 */
@Data
@Component
@ConfigurationProperties(prefix = "integration.github")
public class GitHubProperties {
    
    /**
     * GitHub API base URL.
     */
    private String apiBaseUrl = "https://api.github.com";
    
    /**
     * Personal access token or GitHub App token for authentication.
     * SENSITIVE: Should be loaded from environment variables in production.
     */
    private String token = "";
    
    /**
     * Webhook secret for HMAC-SHA256 signature validation.
     * SENSITIVE: Should be loaded from environment variables in production.
     */
    private String webhookSecret = "";
    
    /**
     * Request timeout for GitHub API calls.
     */
    private int timeoutSeconds = 60;
    
    /**
     * Connection timeout.
     */
    private int connectionTimeoutSeconds = 10;
    
    /**
     * Enable automatic rate limit backoff and retry.
     */
    private boolean enableRateLimitHandling = true;
    
    /**
     * Maximum retries on rate limit or transient errors.
     */
    private int maxRetries = 3;
    
    /**
     * Initial retry delay in milliseconds.
     */
    private int initialRetryDelayMs = 1000;
    
    /**
     * Enable webhook payload validation (mandatory for production).
     */
    private boolean validateWebhookSignature = true;
}
