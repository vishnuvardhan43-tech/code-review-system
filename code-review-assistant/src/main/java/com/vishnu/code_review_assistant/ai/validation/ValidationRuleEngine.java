package com.vishnu.code_review_assistant.ai.validation;

import com.vishnu.code_review_assistant.dto.ai.ConfidenceScoreDTO;
import com.vishnu.code_review_assistant.dto.ai.HallucinationRiskDTO;
import com.vishnu.code_review_assistant.dto.ai.ValidationResultDTO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

@Slf4j
@Component
public class ValidationRuleEngine {

    private final List<ValidationRule> rules;

    public ValidationRuleEngine() {
        this.rules = new ArrayList<>();
        registerDefaultRules();
    }

    public ValidationResultDTO evaluate(ConfidenceScoreDTO confidence,
                                         HallucinationRiskDTO hallucinationRisk,
                                         String originalSeverity,
                                         String correlationId) {
        String adjustedSeverity = originalSeverity;
        List<String> warnings = new ArrayList<>();
        ValidationResultDTO.ValidationAction action = ValidationResultDTO.ValidationAction.ALLOW_PUBLISH;

        for (ValidationRule rule : rules) {
            RuleResult result = rule.evaluate(confidence, hallucinationRisk, originalSeverity);

            if (result.action != null) {
                action = result.action;
            }

            if (result.severityOverride != null) {
                adjustedSeverity = result.severityOverride;
            }

            if (result.warning != null) {
                warnings.add(result.warning);
            }
        }

        ValidationResultDTO result = ValidationResultDTO.builder()
                .action(action)
                .confidence(confidence)
                .hallucinationRisk(hallucinationRisk)
                .originalSeverity(originalSeverity)
                .adjustedSeverity(adjustedSeverity)
                .suppressionReason(action == ValidationResultDTO.ValidationAction.SUPPRESS
                        ? buildSuppressionReason(confidence, hallucinationRisk) : null)
                .warningMessage(!warnings.isEmpty() ? String.join("; ", warnings) : null)
                .build();

        log.debug("[{}] Rule evaluation: action={}, severity={}->{}, warnings={}",
                correlationId, action, originalSeverity, adjustedSeverity, warnings.size());

        return result;
    }

    private void registerDefaultRules() {
        rules.add(new CriticalHallucinationRule());
        rules.add(new LowConfidenceSuppressionRule());
        rules.add(new FabricatedVulnerabilityRule());
        rules.add(new SeverityDowngradeRule());
        rules.add(new VagueClaimWarningRule());
    }

    private String buildSuppressionReason(ConfidenceScoreDTO confidence,
                                           HallucinationRiskDTO hallucinationRisk) {
        StringBuilder sb = new StringBuilder("Finding suppressed: ");
        if (hallucinationRisk != null && hallucinationRisk.isRisky()) {
            sb.append("high hallucination risk");
            if (hallucinationRisk.isFabricatedVulnerability()) {
                sb.append(" (fabricated vulnerability detected)");
            }
        } else if (confidence != null && confidence.isLowConfidence()) {
            sb.append("low confidence (" + confidence.getLevel() + ")");
        } else {
            sb.append("validation policy");
        }
        return sb.toString();
    }

    public record RuleResult(
            ValidationResultDTO.ValidationAction action,
            String severityOverride,
            String warning
    ) {}

    public interface ValidationRule {
        RuleResult evaluate(ConfidenceScoreDTO confidence,
                            HallucinationRiskDTO hallucinationRisk,
                            String originalSeverity);
    }

    private static class CriticalHallucinationRule implements ValidationRule {
        @Override
        public RuleResult evaluate(ConfidenceScoreDTO confidence,
                                    HallucinationRiskDTO hallucinationRisk,
                                    String originalSeverity) {
            if (hallucinationRisk != null
                    && hallucinationRisk.getRiskLevel() == HallucinationRiskDTO.RiskLevel.CRITICAL) {
                return new RuleResult(
                        ValidationResultDTO.ValidationAction.SUPPRESS, null,
                        "Critical hallucination risk detected");
            }
            return new RuleResult(null, null, null);
        }
    }

    private static class LowConfidenceSuppressionRule implements ValidationRule {
        @Override
        public RuleResult evaluate(ConfidenceScoreDTO confidence,
                                    HallucinationRiskDTO hallucinationRisk,
                                    String originalSeverity) {
            if (confidence != null && confidence.isLowConfidence()) {
                String warning = "Low confidence finding (" + String.format("%.0f", confidence.getOverallScore() * 100) + "%)";
                return new RuleResult(
                        ValidationResultDTO.ValidationAction.SUPPRESS, null, warning);
            }
            return new RuleResult(null, null, null);
        }
    }

    private static class FabricatedVulnerabilityRule implements ValidationRule {
        @Override
        public RuleResult evaluate(ConfidenceScoreDTO confidence,
                                    HallucinationRiskDTO hallucinationRisk,
                                    String originalSeverity) {
            if (hallucinationRisk != null && hallucinationRisk.isFabricatedVulnerability()) {
                return new RuleResult(
                        ValidationResultDTO.ValidationAction.SUPPRESS, null,
                        "Fabricated vulnerability indicator detected");
            }
            return new RuleResult(null, null, null);
        }
    }

    private static class SeverityDowngradeRule implements ValidationRule {
        @Override
        public RuleResult evaluate(ConfidenceScoreDTO confidence,
                                    HallucinationRiskDTO hallucinationRisk,
                                    String originalSeverity) {
            if (confidence == null || originalSeverity == null) {
                return new RuleResult(null, null, null);
            }

            if (hallucinationRisk != null
                    && hallucinationRisk.getRiskLevel() == HallucinationRiskDTO.RiskLevel.MEDIUM) {
                String downgraded = downgradeSeverity(originalSeverity);
                if (!downgraded.equals(originalSeverity)) {
                    return new RuleResult(
                            ValidationResultDTO.ValidationAction.DOWNGRADE_SEVERITY,
                            downgraded,
                            "Severity downgraded due to hallucination risk");
                }
            }

            if (confidence.isLowConfidence()) {
                String downgraded = downgradeSeverity(originalSeverity);
                if (!downgraded.equals(originalSeverity)) {
                    return new RuleResult(
                            ValidationResultDTO.ValidationAction.DOWNGRADE_SEVERITY,
                            downgraded,
                            "Severity downgraded due to low confidence");
                }
            }

            if (confidence.isMediumConfidence()) {
                if ("critical".equalsIgnoreCase(originalSeverity)) {
                    return new RuleResult(
                            ValidationResultDTO.ValidationAction.DOWNGRADE_SEVERITY,
                            "major",
                            "Severity downgraded: critical→major (medium confidence)");
                }
            }

            return new RuleResult(null, null, null);
        }

        private String downgradeSeverity(String severity) {
            return switch (severity.toLowerCase()) {
                case "critical" -> "major";
                case "major" -> "minor";
                case "minor" -> "info";
                default -> severity;
            };
        }
    }

    private static class VagueClaimWarningRule implements ValidationRule {
        @Override
        public RuleResult evaluate(ConfidenceScoreDTO confidence,
                                    HallucinationRiskDTO hallucinationRisk,
                                    String originalSeverity) {
            if (hallucinationRisk != null && hallucinationRisk.getDetectedPatterns() != null
                    && hallucinationRisk.getDetectedPatterns().contains("vague_claim")) {
                return new RuleResult(
                        ValidationResultDTO.ValidationAction.ADD_WARNING, null,
                        "Finding contains vague or uncertain language");
            }
            return new RuleResult(null, null, null);
        }
    }
}
