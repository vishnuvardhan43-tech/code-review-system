package com.vishnu.code_review_assistant.unit.ai;

import com.vishnu.code_review_assistant.ai.validation.HallucinationDetectionService;
import com.vishnu.code_review_assistant.dto.AIReviewOutput;
import com.vishnu.code_review_assistant.dto.ai.GroundingValidationDTO;
import com.vishnu.code_review_assistant.dto.ai.HallucinationRiskDTO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class HallucinationDetectionServiceTest {

    private HallucinationDetectionService service;

    @BeforeEach
    void setUp() {
        service = new HallucinationDetectionService();
    }

    @Test
    void shouldDetectFabricatedVulnerability() {
        var issue = createIssue("security", "critical", "src/Auth.java",
                "This code contains a CVE-2024-1234 vulnerability with backdoor access");
        var risk = service.detect(issue, createGrounding(GroundingValidationDTO.ValidationStatus.UNSUPPORTED),
                List.of("src/Auth.java"), "corr-1");
        assertTrue(risk.isFabricatedVulnerability());
        assertEquals(HallucinationRiskDTO.RiskLevel.CRITICAL, risk.getRiskLevel());
    }

    @Test
    void shouldDetectInvalidFileReference() {
        var issue = createIssue("bug", "major", "pom.xml", "This file has a bug");
        var risk = service.detect(issue, createGrounding(GroundingValidationDTO.ValidationStatus.UNSUPPORTED),
                List.of("src/App.java"), "corr-1");
        assertTrue(risk.isInvalidFileReference());
    }

    @Test
    void shouldDetectExaggeratedClaim() {
        var issue = createIssue("performance", "critical", "src/Auth.java",
                "This ALWAYS causes memory leaks EVERYWHERE");
        var risk = service.detect(issue, createGrounding(GroundingValidationDTO.ValidationStatus.PARTIALLY_SUPPORTED),
                List.of("src/Auth.java"), "corr-1");
        assertTrue(risk.isExaggeratedClaim());
    }

    @Test
    void shouldDetectImpossibleSeverity() {
        var issue = createIssue("style", "critical", "src/Auth.java",
                "Use consistent indentation");
        var risk = service.detect(issue, createGrounding(GroundingValidationDTO.ValidationStatus.UNSUPPORTED),
                List.of("src/Auth.java"), "corr-1");
        assertTrue(risk.isImpossibleSeverity());
    }

    @Test
    void shouldDetectVagueClaim() {
        var issue = createIssue("security", "major", "src/Auth.java",
                "This may cause potential issues that might lead to problems");
        var risk = service.detect(issue, createGrounding(GroundingValidationDTO.ValidationStatus.INSUFFICIENT_EVIDENCE),
                List.of("src/Auth.java"), "corr-1");
        assertTrue(risk.getRiskScore() >= 0.1);
    }

    @Test
    void shouldBeLowRiskForNormalIssue() {
        var issue = createIssue("performance", "major", "src/Auth.java",
                "Consider using StringBuilder for string concatenation in loops");
        var risk = service.detect(issue, createGrounding(GroundingValidationDTO.ValidationStatus.SUPPORTED),
                List.of("src/Auth.java"), "corr-1");
        assertEquals(HallucinationRiskDTO.RiskLevel.NONE, risk.getRiskLevel());
        assertFalse(risk.isFabricatedVulnerability());
    }

    @Test
    void shouldHandleNullInputsGracefully() {
        var risk = service.detect(null, null, null, "corr-1");
        assertNotNull(risk);
        assertEquals(HallucinationRiskDTO.RiskLevel.NONE, risk.getRiskLevel());
    }

    @Test
    void shouldDetectBuildConfigAsInvalid() {
        var issue = createIssue("bug", "major", "package.json", "Missing dependency");
        var risk = service.detect(issue, createGrounding(GroundingValidationDTO.ValidationStatus.UNSUPPORTED),
                List.of("src/App.java"), "corr-1");
        assertTrue(risk.isInvalidFileReference());
    }

    private AIReviewOutput.ReviewIssue createIssue(String cat, String sev, String file, String msg) {
        var issue = new AIReviewOutput.ReviewIssue();
        issue.setCategory(cat);
        issue.setSeverity(sev);
        issue.setFile(file);
        issue.setMessage(msg);
        return issue;
    }

    private GroundingValidationDTO createGrounding(GroundingValidationDTO.ValidationStatus status) {
        var g = new GroundingValidationDTO();
        g.setStatus(status);
        return g;
    }
}
