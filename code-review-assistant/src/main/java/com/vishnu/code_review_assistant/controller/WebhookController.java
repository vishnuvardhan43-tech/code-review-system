package com.vishnu.code_review_assistant.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.vishnu.code_review_assistant.dto.WebhookResponseDTO;
import com.vishnu.code_review_assistant.github.EventRoutingResult;
import com.vishnu.code_review_assistant.github.GitHubEventRouter;
import com.vishnu.code_review_assistant.github.RoutingDecision;
import com.vishnu.code_review_assistant.service.WebhookProcessingService;
import com.vishnu.code_review_assistant.util.HmacValidator;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Webhook endpoint for GitHub events.
 * 
 * Receives GitHub webhooks and routes by event type + action.
 * 
 * CRITICAL: This controller reads raw bytes from HttpServletRequest instead of
 * using @RequestBody String. This ensures the HMAC-SHA256 signature is
 * computed over the EXACT bytes GitHub signed — without charset conversion
 * (StringHttpMessageConverter uses ISO-8859-1 by default, which would
 * produce different bytes for non-ASCII payloads after UTF-8 re-encoding).
 * 
 * Flow:
 * 1. Validate X-Hub-Signature-256 (must match our secret)
 * 2. Route by (eventType, action) via GitHubEventRouter
 * 3. Full review / incremental / close → WebhookProcessingService
 * 4. Review event → log + persist only (no AI)
 * 5. Ignored → acknowledge 202, skip processing
 * 6. Return 202 Accepted with appropriate response
 */
@Slf4j
@RestController
@RequestMapping("/webhooks")
public class WebhookController {

    private final WebhookProcessingService webhookProcessingService;
    private final HmacValidator hmacValidator;
    private final GitHubEventRouter eventRouter;
    private final ObjectMapper objectMapper;

    public WebhookController(WebhookProcessingService webhookProcessingService,
                             HmacValidator hmacValidator,
                             GitHubEventRouter eventRouter,
                             ObjectMapper objectMapper) {
        this.webhookProcessingService = webhookProcessingService;
        this.hmacValidator = hmacValidator;
        this.eventRouter = eventRouter;
        this.objectMapper = objectMapper;
    }

    /**
     * GitHub webhook endpoint.
     * 
     * Uses HttpServletRequest to read raw bytes for HMAC validation,
     * avoiding @RequestBody String encoding issues.
     */
    @PostMapping("/github")
    public ResponseEntity<WebhookResponseDTO> handleGithubWebhook(
            @RequestHeader(HttpHeaders.CONTENT_TYPE) String contentType,
            @RequestHeader("X-GitHub-Event") String eventType,
            @RequestHeader("X-GitHub-Delivery") String deliveryId,
            @RequestHeader("X-Hub-Signature-256") String signature,
            HttpServletRequest request) {

        String correlationId = UUID.randomUUID().toString();
        log.info("[{}] Webhook received - EventType: {}, DeliveryId: {}",
                correlationId, eventType, deliveryId);

        try {
            // Read raw request body bytes — CRITICAL: must match GitHub's signing input
            byte[] rawBodyBytes = request.getInputStream().readAllBytes();
            String rawBody = new String(rawBodyBytes, StandardCharsets.UTF_8);

            log.debug("[{}] Raw body bytes read: {} bytes", correlationId, rawBodyBytes.length);

            // Validate signature using EXACT raw bytes
            hmacValidator.validateWebhookSignature(rawBodyBytes, signature, deliveryId);
            log.debug("[{}] Webhook signature validated", correlationId);

            // Extract action from raw payload for routing
            String action = extractAction(rawBody);

            // Route event through router
            EventRoutingResult routing = eventRouter.route(eventType, action);
            log.info("[{}] Event routed: {}/{} → {} ({})",
                    correlationId, eventType, action, routing.getDecision(), routing.getReason());

            // Handle routing decision
            return switch (routing.getDecision()) {
                case FULL_REVIEW, INCREMENTAL, CLOSE -> handleProcessableEvent(
                        rawBody, eventType, deliveryId, correlationId, routing);
                case REVIEW_EVENT -> handleReviewEvent(
                        rawBody, eventType, deliveryId, correlationId);
                case IGNORE -> buildIgnoredResponse(routing, correlationId);
                case UNKNOWN_EVENT -> buildIgnoredResponse(routing, correlationId);
            };

        } catch (Exception e) {
            log.error("[{}] Error processing webhook - DeliveryId: {}", correlationId, deliveryId, e);
            return ResponseEntity.badRequest().body(
                    WebhookResponseDTO.builder()
                            .status("ERROR")
                            .message(e.getMessage())
                            .timestamp(LocalDateTime.now())
                            .correlationId(correlationId)
                            .build()
            );
        }
    }

    private ResponseEntity<WebhookResponseDTO> handleProcessableEvent(
            String rawBody, String eventType, String deliveryId,
            String correlationId, EventRoutingResult routing) {

        String taskId = webhookProcessingService.processWebhookAsync(
                rawBody, eventType, deliveryId, correlationId, routing.getDecision()
        );

        log.info("[{}] Task created - TaskId: {}, Decision: {}", correlationId, taskId, routing.getDecision());

        String message = switch (routing.getDecision()) {
            case FULL_REVIEW -> "Full code review queued";
            case INCREMENTAL -> "Incremental review queued";
            case CLOSE -> "PR close event recorded";
            default -> "Event processed";
        };

        return ResponseEntity.accepted().body(
                WebhookResponseDTO.builder()
                        .status("ACCEPTED")
                        .taskId(taskId)
                        .message(message)
                        .estimatedDurationSeconds(routing.getDecision() == RoutingDecision.CLOSE ? 5 : 60)
                        .timestamp(LocalDateTime.now())
                        .correlationId(correlationId)
                        .build()
        );
    }

    private ResponseEntity<WebhookResponseDTO> handleReviewEvent(
            String rawBody, String eventType, String deliveryId, String correlationId) {

        webhookProcessingService.handleReviewEvent(rawBody, eventType, deliveryId, correlationId);

        return ResponseEntity.accepted().body(
                WebhookResponseDTO.builder()
                        .status("ACCEPTED")
                        .message("Review event recorded (no AI analysis)")
                        .timestamp(LocalDateTime.now())
                        .correlationId(correlationId)
                        .build()
        );
    }

    private ResponseEntity<WebhookResponseDTO> buildIgnoredResponse(
            EventRoutingResult routing, String correlationId) {

        log.debug("[{}] Ignored event: {}/{} - {}", correlationId,
                routing.getEventType(), routing.getAction(), routing.getReason());

        return ResponseEntity.status(HttpStatus.ACCEPTED).body(
                WebhookResponseDTO.builder()
                        .status("IGNORED")
                        .message(routing.getReason())
                        .timestamp(LocalDateTime.now())
                        .correlationId(correlationId)
                        .build()
        );
    }

    /**
     * Extract action field from raw JSON payload.
     * Minimal parsing to avoid full deserialization for routing decisions.
     */
    private String extractAction(String rawBody) {
        try {
            return objectMapper.readTree(rawBody).path("action").asText(null);
        } catch (Exception e) {
            log.warn("Failed to extract action from payload", e);
            return null;
        }
    }

    /**
     * Health check endpoint.
     */
    @GetMapping("/health")
    public ResponseEntity<String> health() {
        return ResponseEntity.ok("OK");
    }

    /**
     * Diagnostic endpoint — shows webhook config state (NEVER expose in production).
     */
    @GetMapping("/diagnostic")
    public ResponseEntity<java.util.Map<String, Object>> diagnostic(
            jakarta.servlet.http.HttpServletRequest request) {
        String secret = hmacValidator.getActiveSecret();
        java.util.Map<String, Object> diag = new java.util.LinkedHashMap<>();
        diag.put("activeProfile", System.getProperty("spring.profiles.active", "not-set"));
        diag.put("secretLength", secret != null ? secret.length() : 0);
        diag.put("secretPrefix", secret != null && secret.length() >= 3 ? secret.substring(0, 3) : "");
        diag.put("validationEnabled", hmacValidator.isValidationEnabled());
        diag.put("requestURL", request.getRequestURL().toString());
        diag.put("serverPort", request.getServerPort());
        diag.put("remoteAddr", request.getRemoteAddr());
        diag.put("localAddr", request.getLocalAddr());
        return ResponseEntity.ok(diag);
    }
}
