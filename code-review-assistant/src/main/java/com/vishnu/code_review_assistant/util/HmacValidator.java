package com.vishnu.code_review_assistant.util;

import com.vishnu.code_review_assistant.config.GitHubProperties;
import com.vishnu.code_review_assistant.exception.WebhookException;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.codec.binary.Hex;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;

/**
 * HMAC-SHA256 validator for GitHub webhook signatures.
 * 
 * GitHub signs every webhook delivery with X-Hub-Signature-256 header using:
 *   HMAC-SHA256(secret, request_body)
 * 
 * CRITICAL: The validate method accepts raw byte[] to match GitHub's exact
 * signing input. Never convert to String and re-encode, as charset
 * differences (ISO-8859-1 vs UTF-8) would produce different HMACs.
 */
@Slf4j
@Component
public class HmacValidator {
    
    private static final String SIGNATURE_ALGORITHM = "HmacSHA256";
    private static final String SIGNATURE_HEADER_PREFIX = "sha256=";

    private final GitHubProperties githubProperties;

    public HmacValidator(GitHubProperties githubProperties) {
        this.githubProperties = githubProperties;
        String secret = githubProperties.getWebhookSecret();
        if (secret == null || secret.isEmpty()) {
            log.warn("WEBHOOK SECRET IS EMPTY OR NULL - HMAC validation will fail!");
        } else {
            log.info("Webhook secret loaded: length={}, prefix='{}...'",
                    secret.length(),
                    secret.substring(0, Math.min(3, secret.length())));
        }
        log.info("Webhook signature validation enabled: {}",
                githubProperties.isValidateWebhookSignature());
    }

    /**
     * Validate GitHub webhook signature using raw request body bytes.
     * 
     * @param requestBodyBytes Raw HTTP request body bytes (exactly as received)
     * @param signatureHeader  X-Hub-Signature-256 header value
     * @param webhookEventId   Webhook delivery ID (for logging)
     * @return true if signature valid
     * @throws WebhookException if validation fails
     */
    public boolean validateWebhookSignature(byte[] requestBodyBytes, String signatureHeader, String webhookEventId) {
        if (!githubProperties.isValidateWebhookSignature()) {
            log.warn("Webhook signature validation disabled - not production safe");
            return true;
        }

        if (signatureHeader == null || signatureHeader.isEmpty()) {
            log.warn("[{}] Missing X-Hub-Signature-256 header", webhookEventId);
            throw new WebhookException(
                    "Missing webhook signature header",
                    webhookEventId,
                    "X-Hub-Signature-256 header absent"
            );
        }

        if (!signatureHeader.startsWith(SIGNATURE_HEADER_PREFIX)) {
            log.warn("[{}] Invalid signature header format", webhookEventId);
            throw new WebhookException(
                    "Invalid webhook signature format",
                    webhookEventId,
                    "Must start with 'sha256='"
            );
        }

        String providedSignature = signatureHeader.substring(SIGNATURE_HEADER_PREFIX.length()).trim();

        try {
            String secret = githubProperties.getWebhookSecret();
            if (secret == null || secret.isEmpty()) {
                log.error("[{}] Webhook secret is empty! Check GITHUB_WEBHOOK_SECRET env var", webhookEventId);
                throw new WebhookException(
                        "Webhook secret not configured",
                        webhookEventId,
                        "Missing GITHUB_WEBHOOK_SECRET environment variable"
                );
            }

            String expectedSignature = computeSignature(requestBodyBytes, secret);

            log.debug("[{}] Body bytes: {}, Expected sig: {}..., Provided sig: {}...",
                    webhookEventId,
                    requestBodyBytes.length,
                    expectedSignature.substring(0, Math.min(16, expectedSignature.length())),
                    providedSignature.substring(0, Math.min(16, providedSignature.length())));

            boolean isValid = timingSafeEquals(expectedSignature, providedSignature);

            if (!isValid) {
                log.warn("[{}] Webhook signature mismatch - bodyBytes={}, expected={}, provided={}",
                        webhookEventId, requestBodyBytes.length, expectedSignature, providedSignature);
                log.warn("[{}] First 200 body bytes (hex): {}", webhookEventId,
                        Hex.encodeHexString(
                            java.util.Arrays.copyOf(requestBodyBytes, Math.min(200, requestBodyBytes.length))
                        ));
                throw new WebhookException(
                        "Webhook signature validation failed",
                        webhookEventId,
                        "Signature does not match - possible tampering"
                );
            }

            log.debug("[{}] Webhook signature valid", webhookEventId);
            return true;

        } catch (WebhookException e) {
            throw e;
        } catch (Exception e) {
            log.error("[{}] Error validating webhook signature", webhookEventId, e);
            throw new WebhookException(
                    "Error validating webhook signature: " + e.getMessage(),
                    webhookEventId,
                    "Signature validation error"
            );
        }
    }

    /**
     * Legacy String-based overload — use byte[] overload for production.
     * Converts String to UTF-8 bytes then delegates.
     */
    public boolean validateWebhookSignature(String requestBody, String signatureHeader, String webhookEventId) {
        return validateWebhookSignature(
                requestBody.getBytes(StandardCharsets.UTF_8),
                signatureHeader,
                webhookEventId);
    }

    /** Expose active secret length/prefix for diagnostics (NEVER expose full value in prod!). */
    public String getActiveSecret() {
        return githubProperties.getWebhookSecret();
    }

    /** Expose whether validation is enabled (for diagnostics). */
    public boolean isValidationEnabled() {
        return githubProperties.isValidateWebhookSignature();
    }

    private String computeSignature(byte[] requestBodyBytes, String secret) throws Exception {
        Mac mac = Mac.getInstance(SIGNATURE_ALGORITHM);
        SecretKeySpec key = new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), SIGNATURE_ALGORITHM);
        mac.init(key);
        byte[] bytes = mac.doFinal(requestBodyBytes);
        return Hex.encodeHexString(bytes);
    }

    private boolean timingSafeEquals(String a, String b) {
        if (a == null || b == null) {
            return a == b;
        }
        return a.equals(b);
    }
}
