package com.vishnu.code_review_assistant.config.health;

import com.vishnu.code_review_assistant.client.OllamaClient;
import com.vishnu.code_review_assistant.config.OllamaProperties;
import org.springframework.boot.actuate.health.Health;
import org.springframework.boot.actuate.health.HealthIndicator;
import org.springframework.stereotype.Component;

@Component
public class OllamaHealthIndicator implements HealthIndicator {

    private final OllamaClient ollamaClient;
    private final OllamaProperties ollamaProperties;

    public OllamaHealthIndicator(OllamaClient ollamaClient, OllamaProperties ollamaProperties) {
        this.ollamaClient = ollamaClient;
        this.ollamaProperties = ollamaProperties;
    }

    @Override
    public Health health() {
        if (ollamaClient.isHealthy()) {
            return Health.up()
                    .withDetail("model", ollamaProperties.getModel())
                    .withDetail("embeddingModel", ollamaProperties.getEmbeddingModel())
                    .withDetail("baseUrl", ollamaProperties.getBaseUrl())
                    .build();
        }
        return Health.down()
                .withDetail("model", ollamaProperties.getModel())
                .withDetail("baseUrl", ollamaProperties.getBaseUrl())
                .withDetail("error", "Ollama service not reachable")
                .build();
    }
}
