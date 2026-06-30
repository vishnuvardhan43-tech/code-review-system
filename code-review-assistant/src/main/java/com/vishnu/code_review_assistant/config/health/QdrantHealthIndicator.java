package com.vishnu.code_review_assistant.config.health;

import com.vishnu.code_review_assistant.client.QdrantClient;
import com.vishnu.code_review_assistant.config.QdrantProperties;
import org.springframework.boot.actuate.health.Health;
import org.springframework.boot.actuate.health.HealthIndicator;
import org.springframework.stereotype.Component;

@Component
public class QdrantHealthIndicator implements HealthIndicator {

    private final QdrantClient qdrantClient;
    private final QdrantProperties qdrantProperties;

    public QdrantHealthIndicator(QdrantClient qdrantClient, QdrantProperties qdrantProperties) {
        this.qdrantClient = qdrantClient;
        this.qdrantProperties = qdrantProperties;
    }

    @Override
    public Health health() {
        if (!qdrantProperties.isEnabled()) {
            return Health.up().withDetail("status", "disabled").build();
        }

        if (qdrantClient.isHealthy()) {
            return Health.up()
                    .withDetail("collection", qdrantProperties.getCollectionName())
                    .withDetail("vectorDimension", qdrantProperties.getVectorDimension())
                    .withDetail("baseUrl", qdrantProperties.getBaseUrl())
                    .build();
        }

        if (qdrantProperties.isGracefulDegradation()) {
            return Health.status("DEGRADED")
                    .withDetail("baseUrl", qdrantProperties.getBaseUrl())
                    .withDetail("error", "Qdrant not reachable — operating in degraded mode")
                    .build();
        }

        return Health.down()
                .withDetail("baseUrl", qdrantProperties.getBaseUrl())
                .withDetail("error", "Qdrant service not reachable")
                .build();
    }
}
