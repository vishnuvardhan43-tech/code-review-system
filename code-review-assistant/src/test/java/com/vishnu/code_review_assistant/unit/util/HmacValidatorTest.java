package com.vishnu.code_review_assistant.unit.util;

import com.vishnu.code_review_assistant.config.GitHubProperties;
import com.vishnu.code_review_assistant.util.HmacValidator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class HmacValidatorTest {

    @Mock
    private GitHubProperties gitHubProperties;

    private HmacValidator validator;

    @BeforeEach
    void setUp() {
        when(gitHubProperties.isValidateWebhookSignature()).thenReturn(true);
        validator = new HmacValidator(gitHubProperties);
    }

    @Test
    void shouldValidateValidSignature() {
        when(gitHubProperties.getWebhookSecret()).thenReturn("test-secret-123");
        String body = "{\"action\":\"opened\"}";
        String sig = computeHmac(body, "test-secret-123");
        assertTrue(validator.validateWebhookSignature(body, "sha256=" + sig, "delivery-1"));
    }

    @Test
    void shouldThrowOnInvalidSignature() {
        when(gitHubProperties.getWebhookSecret()).thenReturn("test-secret-123");
        assertThrows(Exception.class,
                () -> validator.validateWebhookSignature("body", "sha256=invalid", "delivery-1"));
    }

    @Test
    void shouldThrowOnMissingSignature() {
        assertThrows(Exception.class,
                () -> validator.validateWebhookSignature("body", null, "delivery-1"));
    }

    @Test
    void shouldThrowOnBadPrefix() {
        assertThrows(Exception.class,
                () -> validator.validateWebhookSignature("body", "md5=abc", "delivery-1"));
    }

    @Test
    void shouldSkipValidationWhenDisabled() {
        when(gitHubProperties.isValidateWebhookSignature()).thenReturn(false);
        assertTrue(validator.validateWebhookSignature("body", null, "delivery-1"));
    }

    private String computeHmac(String body, String secret) {
        try {
            var mac = javax.crypto.Mac.getInstance("HmacSHA256");
            mac.init(new javax.crypto.spec.SecretKeySpec(secret.getBytes(), "HmacSHA256"));
            byte[] bytes = mac.doFinal(body.getBytes());
            var hex = new StringBuilder();
            for (byte b : bytes) hex.append(String.format("%02x", b));
            return hex.toString();
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }
}
