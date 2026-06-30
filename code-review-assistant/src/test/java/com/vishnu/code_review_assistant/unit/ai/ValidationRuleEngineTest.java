package com.vishnu.code_review_assistant.unit.ai;

import com.vishnu.code_review_assistant.ai.validation.ValidationRuleEngine;
import com.vishnu.code_review_assistant.dto.ai.ConfidenceScoreDTO;
import com.vishnu.code_review_assistant.dto.ai.HallucinationRiskDTO;
import com.vishnu.code_review_assistant.dto.ai.ValidationResultDTO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ValidationRuleEngineTest {

    private ValidationRuleEngine engine;

    @BeforeEach
    void setUp() {
        engine = new ValidationRuleEngine();
    }

    @Test
    void shouldSuppressCriticalHallucination() {
        var risk = createHallucination(HallucinationRiskDTO.RiskLevel.CRITICAL, 0.9, true);
        var confidence = createConfidence(0.8);
        var result = engine.evaluate(confidence, risk, "critical", "corr-1");
        assertEquals(ValidationResultDTO.ValidationAction.SUPPRESS, result.getAction());
        assertTrue(result.isSuppressed());
    }

    @Test
    void shouldSuppressLowConfidenceWithInfoSeverity() {
        var risk = createHallucination(HallucinationRiskDTO.RiskLevel.NONE, 0.0, false);
        var confidence = createConfidence(0.30);
        // "info" severity stays "info" after downgrade (no-op), so suppression rule wins
        var result = engine.evaluate(confidence, risk, "info", "corr-1");
        assertEquals(ValidationResultDTO.ValidationAction.SUPPRESS, result.getAction());
        assertTrue(result.isSuppressed());
    }

    @Test
    void shouldDowngradeCriticalForMediumRisk() {
        var risk = createHallucination(HallucinationRiskDTO.RiskLevel.MEDIUM, 0.5, false);
        var confidence = createConfidence(0.6);
        var result = engine.evaluate(confidence, risk, "critical", "corr-1");
        assertEquals(ValidationResultDTO.ValidationAction.DOWNGRADE_SEVERITY, result.getAction());
        assertEquals("major", result.getAdjustedSeverity());
    }

    @Test
    void shouldDowngradeLowConfidenceMajorToMinor() {
        var risk = createHallucination(HallucinationRiskDTO.RiskLevel.NONE, 0.0, false);
        var confidence = createConfidence(0.35);
        var result = engine.evaluate(confidence, risk, "major", "corr-1");
        assertEquals(ValidationResultDTO.ValidationAction.DOWNGRADE_SEVERITY, result.getAction());
        assertEquals("minor", result.getAdjustedSeverity());
    }

    @Test
    void shouldAllowPublishForHighConfidenceLowRisk() {
        var risk = createHallucination(HallucinationRiskDTO.RiskLevel.NONE, 0.0, false);
        var confidence = createConfidence(0.85);
        var result = engine.evaluate(confidence, risk, "minor", "corr-1");
        assertEquals(ValidationResultDTO.ValidationAction.ALLOW_PUBLISH, result.getAction());
        assertFalse(result.isSuppressed());
    }

    @Test
    void shouldAllowPublishForInfoSeverity() {
        var risk = createHallucination(HallucinationRiskDTO.RiskLevel.LOW, 0.2, false);
        var confidence = createConfidence(0.75);
        var result = engine.evaluate(confidence, risk, "info", "corr-1");
        assertEquals(ValidationResultDTO.ValidationAction.ALLOW_PUBLISH, result.getAction());
    }

    private HallucinationRiskDTO createHallucination(HallucinationRiskDTO.RiskLevel level, double score, boolean fabricated) {
        var risk = new HallucinationRiskDTO();
        risk.setRiskLevel(level);
        risk.setRiskScore(score);
        risk.setFabricatedVulnerability(fabricated);
        risk.setExaggeratedClaim(false);
        risk.setInvalidFileReference(false);
        risk.setImpossibleSeverity(false);
        return risk;
    }

    private ConfidenceScoreDTO createConfidence(double score) {
        var conf = new ConfidenceScoreDTO();
        conf.setOverallScore(score);
        conf.setGroundingStrength(score);
        conf.setRetrievalRelevance(score);
        conf.setSeverityPlausibility(score);
        conf.setCategoryConsistency(score);
        return conf;
    }
}
