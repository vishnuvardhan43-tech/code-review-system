package com.vishnu.code_review_assistant.client;

import com.vishnu.code_review_assistant.config.OllamaProperties;
import com.vishnu.code_review_assistant.dto.OllamaResponseDTO;
import com.vishnu.code_review_assistant.exception.OllamaException;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientException;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

/**
 * HTTP client for Ollama LLM inference.
 * Communicates with Ollama /api/generate endpoint.
 */
@Slf4j
@Component
public class OllamaClient {
    
    private final WebClient ollamaWebClient;
    private final OllamaProperties ollamaProperties;

    public OllamaClient(WebClient ollamaWebClient, OllamaProperties ollamaProperties) {
        this.ollamaWebClient = ollamaWebClient;
        this.ollamaProperties = ollamaProperties;
    }

    @CircuitBreaker(name = "ollamaCircuitBreaker")
    public CompletableFuture<OllamaResponseDTO> generateReview(String prompt, String correlationId) {
        long startTime = System.currentTimeMillis();
        
        log.debug("[{}] Calling Ollama inference - Model: {}, PromptLength: {}", 
                correlationId, ollamaProperties.getModel(), prompt.length());

        var requestBody = OllamaRequestDTO.builder()
                .model(ollamaProperties.getModel())
                .prompt(prompt)
                .temperature(ollamaProperties.getTemperature())
                .topP(ollamaProperties.getTopP())
                .numPredict(ollamaProperties.getNumPredict())
                .stream(false)
                .build();

        try {
            return ollamaWebClient.post()
                    .uri("/api/generate")
                    .contentType(MediaType.APPLICATION_JSON)
                    .bodyValue(requestBody)
                    .retrieve()
                    .bodyToMono(OllamaResponseDTO.class)
                    .timeout(Duration.ofSeconds(ollamaProperties.getTimeoutSeconds()))
                    .toFuture()
                    .orTimeout(ollamaProperties.getTimeoutSeconds() * 2L, TimeUnit.SECONDS)
                    .handle((response, error) -> {
                        long duration = System.currentTimeMillis() - startTime;
                        
                        if (error != null) {
                            log.error("[{}] Ollama inference failed - Duration: {}ms, Error: {}", 
                                    correlationId, duration, error.getMessage());
                            
                            if (error instanceof java.util.concurrent.TimeoutException
                                    || (error.getCause() != null && error.getCause() instanceof java.util.concurrent.TimeoutException)) {
                                throw new OllamaException(
                                        "Ollama timeout after " + ollamaProperties.getTimeoutSeconds() + "s",
                                        true, 0, duration);
                            }
                            throw new OllamaException(
                                    "Ollama inference error: " + error.getMessage(),
                                    true, 0, duration);
                        }
                        
                        log.info("[{}] Ollama inference successful - Duration: {}ms, TokensOut: {}", 
                                correlationId, duration, response.getEvalCount());
                        return response;
                    });

        } catch (Exception e) {
            log.error("[{}] Error preparing Ollama request", correlationId, e);
            throw new OllamaException("Error preparing request: " + e.getMessage(), e, true);
        }
    }

    /**
     * Generate text embedding using Ollama embedding model.
     * Calls /api/embeddings endpoint for vector generation.
     */
    public CompletableFuture<List<Float>> generateEmbedding(String text, String correlationId) {
        long startTime = System.currentTimeMillis();

        log.debug("[{}] Generating embedding - Model: {}, TextLength: {}",
                correlationId, ollamaProperties.getEmbeddingModel(), text.length());

        var requestBody = OllamaEmbeddingRequestDTO.builder()
                .model(ollamaProperties.getEmbeddingModel())
                .prompt(text)
                .build();

        try {
            return ollamaWebClient.post()
                    .uri("/api/embeddings")
                    .contentType(MediaType.APPLICATION_JSON)
                    .bodyValue(requestBody)
                    .retrieve()
                    .bodyToMono(OllamaEmbeddingResponseDTO.class)
                    .timeout(Duration.ofSeconds(ollamaProperties.getTimeoutSeconds()))
                    .toFuture()
                    .handle((response, error) -> {
                        long duration = System.currentTimeMillis() - startTime;

                        if (error != null) {
                            log.error("[{}] Embedding generation failed - Duration: {}ms, Error: {}",
                                    correlationId, duration, error.getMessage());
                            throw new OllamaException(
                                    "Embedding error: " + error.getMessage(), error, true);
                        }

                        log.info("[{}] Embedding generated - Duration: {}ms, Dimensions: {}",
                                correlationId, duration, response.getEmbedding().size());
                        return response.getEmbedding();
                    });

        } catch (Exception e) {
            log.error("[{}] Error preparing embedding request", correlationId, e);
            throw new OllamaException("Error preparing embedding: " + e.getMessage(), e, true);
        }
    }

    /**
     * Health check for Ollama service.
     */
    public boolean isHealthy() {
        try {
            return ollamaWebClient.get()
                    .uri("/")
                    .retrieve()
                    .toBodilessEntity()
                    .timeout(Duration.ofSeconds(5))
                    .toFuture()
                    .thenApply(response -> response.getStatusCode().is2xxSuccessful())
                    .get();
        } catch (Exception e) {
            log.warn("Ollama health check failed: {}", e.getMessage());
            return false;
        }
    }

    /**
     * Ollama /api/generate request DTO.
     */
    @lombok.Data
    @lombok.NoArgsConstructor
    @lombok.AllArgsConstructor
    @lombok.Builder
    public static class OllamaRequestDTO {
        private String model;
        private String prompt;
        private double temperature;
        private double topP;
        private int numPredict;
        private boolean stream;
    }

    /**
     * Ollama /api/embeddings request DTO.
     */
    @lombok.Data
    @lombok.NoArgsConstructor
    @lombok.AllArgsConstructor
    @lombok.Builder
    public static class OllamaEmbeddingRequestDTO {
        private String model;
        private String prompt;
    }

    /**
     * Ollama /api/embeddings response DTO.
     */
    @lombok.Data
    @lombok.NoArgsConstructor
    @lombok.AllArgsConstructor
    public static class OllamaEmbeddingResponseDTO {
        private List<Float> embedding;
    }
}
