package com.vishnu.code_review_assistant.ai.validation;

import com.vishnu.code_review_assistant.dto.AIReviewOutput;
import com.vishnu.code_review_assistant.dto.ai.GroundingValidationDTO;
import com.vishnu.code_review_assistant.dto.ai.HallucinationRiskDTO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

@Slf4j
@Service
public class HallucinationDetectionService {

    private static final Set<String> EXAGGERATION_PATTERNS = Set.of(
            "always", "never", "every", "all", "none", "impossible",
            "guaranteed", "definitely", "undoubtedly", "without question",
            "obviously", "clearly", "trivially", "easily",
            "everywhere", "throughout", "massive", "extreme"
    );

    private static final Set<String> FABRICATED_VULNERABILITY_KEYWORDS = Set.of(
            "CVE-", "zero-day", "backdoor", "remote code execution",
            "RCE", "arbitrary code", "memory corruption",
            "use-after-free", "double-free", "buffer overflow"
    );

    private static final Set<String> VAGUE_CLAIM_PATTERNS = Set.of(
            "may cause", "might lead to", "could potentially",
            "possibly result in", "it seems", "appears to be",
            "might be", "could be", "i think", "i believe",
            "probably", "likely", "potentially"
    );

    private static final Set<String> INVALID_FILE_PATTERNS = Set.of(
            "pom.xml", "build.gradle", "package.json",
            "dockerfile", "docker-compose", "readme.md",
            ".gitignore", ".env", "node_modules"
    );

    private static final Pattern FILE_REFERENCE = Pattern.compile(
            "(?:file|in)\\s+[\"']?([\\w./-]+\\.[a-zA-Z]{1,4})[\"']?",
            Pattern.CASE_INSENSITIVE
    );

    public HallucinationRiskDTO detect(AIReviewOutput.ReviewIssue issue,
                                        GroundingValidationDTO grounding,
                                        List<String> availableFiles,
                                        String correlationId) {
        List<String> patterns = new ArrayList<>();
        List<String> flaggedPhrases = new ArrayList<>();
        double riskScore = 0.0;

        boolean fabricatedVulnerability = detectFabricatedVulnerability(issue, patterns, flaggedPhrases);
        if (fabricatedVulnerability) riskScore += 0.4;

        boolean invalidFileRef = detectInvalidFileReference(issue, availableFiles, patterns, flaggedPhrases);
        if (invalidFileRef) riskScore += 0.25;

        boolean exaggeratedClaim = detectExaggeratedClaim(issue, patterns, flaggedPhrases);
        if (exaggeratedClaim) riskScore += 0.2;

        boolean impossibleSeverity = detectImpossibleSeverity(issue, grounding, patterns);
        if (impossibleSeverity) riskScore += 0.15;

        boolean vagueClaim = detectVagueClaim(issue, patterns, flaggedPhrases);
        if (vagueClaim) riskScore += 0.1;

        if (grounding != null && grounding.isSupported()) {
            riskScore = Math.max(0, riskScore - 0.2);
        }

        riskScore = Math.max(0.0, Math.min(1.0, riskScore));

        HallucinationRiskDTO.RiskLevel level = resolveRiskLevel(riskScore, fabricatedVulnerability);

        String explanation = buildExplanation(level, patterns);

        return HallucinationRiskDTO.builder()
                .riskScore(Math.round(riskScore * 100.0) / 100.0)
                .riskLevel(level)
                .detectedPatterns(patterns)
                .flaggedPhrases(flaggedPhrases)
                .fabricatedVulnerability(fabricatedVulnerability)
                .invalidFileReference(invalidFileRef)
                .exaggeratedClaim(exaggeratedClaim)
                .impossibleSeverity(impossibleSeverity)
                .explanation(explanation)
                .build();
    }

    private boolean detectFabricatedVulnerability(AIReviewOutput.ReviewIssue issue,
                                                   List<String> patterns,
                                                   List<String> flaggedPhrases) {
        if (issue == null || issue.getMessage() == null) return false;

        String message = issue.getMessage().toLowerCase();
        for (String keyword : FABRICATED_VULNERABILITY_KEYWORDS) {
            if (message.contains(keyword.toLowerCase())) {
                patterns.add("fabricated_vulnerability");
                flaggedPhrases.add(keyword);
                return true;
            }
        }
        return false;
    }

    private boolean detectInvalidFileReference(AIReviewOutput.ReviewIssue issue,
                                                List<String> availableFiles,
                                                List<String> patterns,
                                                List<String> flaggedPhrases) {
        if (issue == null || issue.getFile() == null) return false;

        String file = issue.getFile().toLowerCase();

        for (String invalidPattern : INVALID_FILE_PATTERNS) {
            if (file.contains(invalidPattern)) {
                patterns.add("invalid_file_reference");
                flaggedPhrases.add("file: " + file);
                return true;
            }
        }

        if (availableFiles != null && !availableFiles.isEmpty()) {
            boolean fileExists = availableFiles.stream()
                    .anyMatch(f -> f.equalsIgnoreCase(file)
                            || f.endsWith("/" + file));
            if (!fileExists && !file.isEmpty()) {
                patterns.add("non_existent_file");
                flaggedPhrases.add("unrecognized: " + file);
                return true;
            }
        }

        return false;
    }

    private boolean detectExaggeratedClaim(AIReviewOutput.ReviewIssue issue,
                                            List<String> patterns,
                                            List<String> flaggedPhrases) {
        if (issue == null || issue.getMessage() == null) return false;

        String message = issue.getMessage().toLowerCase();
        boolean found = false;

        for (String pattern : EXAGGERATION_PATTERNS) {
            if (message.contains(pattern)) {
                patterns.add("exaggerated_claim");
                flaggedPhrases.add(pattern);
                found = true;
            }
        }

        return found;
    }

    private boolean detectImpossibleSeverity(AIReviewOutput.ReviewIssue issue,
                                              GroundingValidationDTO grounding,
                                              List<String> patterns) {
        if (issue == null || issue.getSeverity() == null) return false;

        boolean isCritical = "critical".equalsIgnoreCase(issue.getSeverity());

        if (isCritical && grounding != null && !grounding.isSupported()) {
            patterns.add("impossible_severity");
            return true;
        }

        if (isCritical && "style".equalsIgnoreCase(issue.getCategory())) {
            patterns.add("impossible_severity");
            return true;
        }

        return false;
    }

    private boolean detectVagueClaim(AIReviewOutput.ReviewIssue issue,
                                      List<String> patterns,
                                      List<String> flaggedPhrases) {
        if (issue == null || issue.getMessage() == null) return false;

        String message = issue.getMessage().toLowerCase();
        boolean found = false;

        for (String pattern : VAGUE_CLAIM_PATTERNS) {
            if (message.contains(pattern)) {
                patterns.add("vague_claim");
                flaggedPhrases.add(pattern);
                found = true;
            }
        }

        return found;
    }

    private HallucinationRiskDTO.RiskLevel resolveRiskLevel(double riskScore,
                                                             boolean fabricatedVulnerability) {
        if (fabricatedVulnerability) return HallucinationRiskDTO.RiskLevel.CRITICAL;
        if (riskScore >= 0.7) return HallucinationRiskDTO.RiskLevel.HIGH;
        if (riskScore >= 0.4) return HallucinationRiskDTO.RiskLevel.MEDIUM;
        if (riskScore >= 0.15) return HallucinationRiskDTO.RiskLevel.LOW;
        return HallucinationRiskDTO.RiskLevel.NONE;
    }

    private String buildExplanation(HallucinationRiskDTO.RiskLevel level, List<String> patterns) {
        if (patterns.isEmpty()) return "No hallucination indicators detected";
        return "Risk: " + level.name() + " — " + String.join(", ", patterns);
    }
}
