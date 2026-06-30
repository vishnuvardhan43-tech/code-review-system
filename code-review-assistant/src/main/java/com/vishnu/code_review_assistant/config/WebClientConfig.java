package com.vishnu.code_review_assistant.config;

import io.netty.channel.ChannelOption;
import io.netty.handler.timeout.ReadTimeoutHandler;
import io.netty.handler.timeout.WriteTimeoutHandler;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.reactive.ReactorClientHttpConnector;
import org.springframework.web.reactive.function.client.ExchangeFilterFunction;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;
import reactor.netty.http.client.HttpClient;
import reactor.netty.resources.ConnectionProvider;

import com.vishnu.code_review_assistant.github.GitHubRateLimitManager;
import com.vishnu.code_review_assistant.github.RateLimitDecision;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * WebClient configuration for non-blocking HTTP communication.
 * Used for all external API calls: Ollama, Qdrant, GitHub.
 * 
 * WebClient advantages over RestTemplate:
 * - Non-blocking (handles 100s of concurrent requests with few threads)
 * - Better resource utilization
 * - Supports CompletableFuture integration
 * - Natural fit for reactive async patterns
 */
@Configuration
@Slf4j
public class WebClientConfig {

    /**
     * Default WebClient builder (reusable across services).
     * Configured with standard timeouts and connection pooling.
     */
    @Bean
    public WebClient.Builder webClientBuilder() {
        HttpClient httpClient = createHttpClient(10, 30);
        
        return WebClient.builder()
                .clientConnector(new ReactorClientHttpConnector(httpClient))
                .defaultHeader(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                .defaultHeader(HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON_VALUE);
    }

    /**
     * Ollama-specific WebClient with longer timeout (LLM inference is slow).
     * Inference typically takes 10-60 seconds for code analysis.
     */
    @Bean
    public WebClient ollamaWebClient(OllamaProperties ollamaProperties) {
        HttpClient httpClient = createHttpClient(
                ollamaProperties.getConnectionTimeoutSeconds(),
                ollamaProperties.getTimeoutSeconds()
        );
        
        return WebClient.builder()
                .baseUrl(ollamaProperties.getBaseUrl())
                .clientConnector(new ReactorClientHttpConnector(httpClient))
                .defaultHeader(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                .build();
    }

    /**
     * Qdrant-specific WebClient for vector database API calls.
     */
    @Bean
    public WebClient qdrantWebClient(QdrantProperties qdrantProperties) {
        HttpClient httpClient = createHttpClient(
                qdrantProperties.getConnectionTimeoutSeconds(),
                qdrantProperties.getTimeoutSeconds()
        );
        
        WebClient.Builder builder = WebClient.builder()
                .baseUrl(qdrantProperties.getBaseUrl())
                .clientConnector(new ReactorClientHttpConnector(httpClient))
                .defaultHeader(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE);
        
        // Add API key if configured
        if (qdrantProperties.getApiKey() != null && !qdrantProperties.getApiKey().isEmpty()) {
            builder.defaultHeader("api-key", qdrantProperties.getApiKey());
        }
        
        return builder.build();
    }

    /**
     * GitHub-specific WebClient for GitHub API calls.
     * Includes authentication token in headers.
     */
    @Bean
    public WebClient githubWebClient(GitHubProperties githubProperties,
                                      GitHubRateLimitManager rateLimitManager) {
        HttpClient httpClient = createHttpClient(
                githubProperties.getConnectionTimeoutSeconds(),
                githubProperties.getTimeoutSeconds()
        );
        
        return WebClient.builder()
                .baseUrl(githubProperties.getApiBaseUrl())
                .clientConnector(new ReactorClientHttpConnector(httpClient))
                .filter(gitHubRateLimitRequestFilter(rateLimitManager))
                .filter(gitHubRateLimitResponseFilter(rateLimitManager))
                .defaultHeader(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                .defaultHeader(HttpHeaders.ACCEPT, "application/vnd.github.v3+json")
                .defaultHeader(HttpHeaders.AUTHORIZATION, "token " + githubProperties.getToken())
                .build();
    }

    private ExchangeFilterFunction gitHubRateLimitRequestFilter(GitHubRateLimitManager manager) {
        return ExchangeFilterFunction.ofRequestProcessor(request -> {
            RateLimitDecision decision = manager.decide(determinePriority(request));

            return switch (decision) {
                case PROCEED -> Mono.just(request);
                case DELAY -> {
                    long backoff = manager.getBackoffMillis();
                    log.warn("Rate-limit delay: {}ms backoff for {}", backoff, request.url());
                    yield Mono.delay(Duration.ofMillis(backoff))
                            .then(Mono.just(request));
                }
                case REJECT -> {
                    log.error("Rate-limit REJECTED: {}", request.url());
                    yield Mono.error(new RuntimeException("GitHub API rate-limit exceeded"));
                }
            };
        });
    }

    private ExchangeFilterFunction gitHubRateLimitResponseFilter(GitHubRateLimitManager manager) {
        return ExchangeFilterFunction.ofResponseProcessor(response -> {
            List<String> remaining = response.headers().header("X-RateLimit-Remaining");
            List<String> reset = response.headers().header("X-RateLimit-Reset");
            List<String> limit = response.headers().header("X-RateLimit-Limit");

            if (!remaining.isEmpty() && !reset.isEmpty()) {
                int remainingInt = Integer.parseInt(remaining.get(0));
                long resetEpoch = Long.parseLong(reset.get(0));
                int limitInt = limit.isEmpty() ? 5000 : Integer.parseInt(limit.get(0));

                manager.update(remainingInt, limitInt, resetEpoch);
            }

            return Mono.just(response);
        });
    }

    private GitHubRateLimitManager.RequestPriority determinePriority(org.springframework.web.reactive.function.client.ClientRequest request) {
        String path = request.url().getPath();
        if (path.contains("/health") || path.contains("/user")) {
            return GitHubRateLimitManager.RequestPriority.NORMAL;
        }
        return GitHubRateLimitManager.RequestPriority.CRITICAL;
    }

    /**
     * Create configured HttpClient with connection and read/write timeouts.
     */
    private HttpClient createHttpClient(int connectionTimeoutSeconds, int readWriteTimeoutSeconds) {
        ConnectionProvider provider = ConnectionProvider.builder("code-review-pool")
                .maxConnections(500)
                .maxIdleTime(Duration.ofSeconds(60))
                .build();
        
        return HttpClient.create(provider)
                .option(ChannelOption.CONNECT_TIMEOUT_MILLIS, connectionTimeoutSeconds * 1000)
                .option(ChannelOption.SO_KEEPALIVE, true)
                .doOnConnected(conn -> conn
                        .addHandlerLast(new ReadTimeoutHandler(readWriteTimeoutSeconds, TimeUnit.SECONDS))
                        .addHandlerLast(new WriteTimeoutHandler(readWriteTimeoutSeconds, TimeUnit.SECONDS))
                );
    }
}
