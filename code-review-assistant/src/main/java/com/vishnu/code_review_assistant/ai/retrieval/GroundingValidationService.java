package com.vishnu.code_review_assistant.ai.retrieval;

import com.vishnu.code_review_assistant.dto.AIReviewOutput;
import com.vishnu.code_review_assistant.dto.ai.GroundingValidationDTO;
import com.vishnu.code_review_assistant.dto.ai.RankedRetrievalDTO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Slf4j
@Service
public class GroundingValidationService {

    private static final double STRONG_MATCH_THRESHOLD = 0.35;
    private static final double PARTIAL_MATCH_THRESHOLD = 0.15;
    private static final int MIN_EVIDENCE_LENGTH = 10;

    private static final Set<String> HALLUCINATION_PATTERNS = Set.of(
            "major refactor", "complete rewrite", "all instances",
            "everywhere", "throughout the codebase", "always",
            "never", "impossible", "trivial", "obviously"
    );

    private static final Set<String> UNSUPPORTED_TOPICS = Set.of(
            "test coverage", "unit test", "integration test",
            "documentation", "readme", "api docs",
            "third.parth", "external.library", "dependency.version"
    );

    public GroundingResult validate(AIReviewOutput review,
                                     List<RankedRetrievalDTO> context,
                                     String correlationId) {
        if (review == null || review.getIssues() == null || review.getIssues().isEmpty()) {
            return new GroundingResult(List.of(), 0, 0, 1.0);
        }

        long startTime = System.currentTimeMillis();
        List<GroundingValidationDTO> validations = new ArrayList<>();
        int supported = 0;
        int unsupported = 0;

        String combinedContext = buildCombinedContext(context);

        for (AIReviewOutput.ReviewIssue issue : review.getIssues()) {
            GroundingValidationDTO validation = validateIssue(issue, combinedContext, context);
            validations.add(validation);

            if (validation.isSupported()) {
                supported++;
            } else if (validation.requiresReview()) {
                unsupported++;
            }
        }

        double supportRatio = validations.size() > 0
                ? (double) supported / validations.size() : 1.0;

        long duration = System.currentTimeMillis() - startTime;

        log.info("[{}] Grounding validation complete - Issues: {}, Supported: {}, "
                        + "Unsupported: {}, SupportRatio: {:.2f}, Duration: {}ms",
                correlationId, validations.size(), supported, unsupported,
                supportRatio, duration);

        return new GroundingResult(validations, supported, unsupported, supportRatio);
    }

    private GroundingValidationDTO validateIssue(AIReviewOutput.ReviewIssue issue,
                                                  String combinedContext,
                                                  List<RankedRetrievalDTO> context) {
        String issueText = buildIssueText(issue);
        List<String> evidence = new ArrayList<>();

        boolean hasDirectMatch = findDirectMatch(issue, combinedContext, evidence);
        boolean hasFileMatch = hasFileInContext(issue.getFile(), combinedContext);
        boolean hasKeywordOverlap = hasKeywordOverlap(issueText, combinedContext);

        double confidenceScore = calculateConfidence(
                hasDirectMatch, hasFileMatch, hasKeywordOverlap);
        boolean hallucinationRisk = detectHallucinationRisk(issueText);

        GroundingValidationDTO.ValidationStatus status;
        String unsupportedReason = null;

        if (hallucinationRisk) {
            status = GroundingValidationDTO.ValidationStatus.UNSUPPORTED;
            unsupportedReason = "Contains exaggerated language patterns";
        } else if (hasDirectMatch && hasFileMatch) {
            status = GroundingValidationDTO.ValidationStatus.SUPPORTED;
        } else if (hasDirectMatch || (hasFileMatch && hasKeywordOverlap)) {
            status = GroundingValidationDTO.ValidationStatus.PARTIALLY_SUPPORTED;
        } else if (hasFileMatch || hasKeywordOverlap) {
            status = GroundingValidationDTO.ValidationStatus.INSUFFICIENT_EVIDENCE;
            unsupportedReason = "Limited supporting evidence in retrieved context";
        } else {
            status = GroundingValidationDTO.ValidationStatus.UNSUPPORTED;
            unsupportedReason = "No supporting evidence found in retrieved context";
        }

        if (isUnsupportedTopic(issueText)) {
            status = GroundingValidationDTO.ValidationStatus.UNSUPPORTED;
            unsupportedReason = "Topic not covered by current code changes";
        }

        return GroundingValidationDTO.builder()
                .findingText(issueText)
                .findingFile(issue.getFile())
                .findingLine(issue.getLine())
                .findingSeverity(issue.getSeverity())
                .supportedByRetrieval(status == GroundingValidationDTO.ValidationStatus.SUPPORTED)
                .confidenceScore(Math.round(confidenceScore * 100.0) / 100.0)
                .supportingEvidence(evidence)
                .unsupportedReason(unsupportedReason)
                .status(status)
                .build();
    }

    private boolean findDirectMatch(AIReviewOutput.ReviewIssue issue,
                                     String combinedContext,
                                     List<String> evidence) {
        if (issue.getFile() != null && combinedContext.contains(issue.getFile())) {
            evidence.add("File reference found: " + issue.getFile());
        }

        if (issue.getMessage() != null) {
            String[] keywords = extractKeywords(issue.getMessage());
            int matchCount = 0;

            for (String keyword : keywords) {
                if (combinedContext.toLowerCase().contains(keyword.toLowerCase())) {
                    matchCount++;
                }
            }

            double overlap = keywords.length > 0 ? (double) matchCount / keywords.length : 0;
            if (overlap >= STRONG_MATCH_THRESHOLD) {
                evidence.add("Keyword overlap: " + matchCount + "/" + keywords.length);
                return true;
            }
        }

        return false;
    }

    private boolean hasFileInContext(String file, String combinedContext) {
        if (file == null || combinedContext == null) return false;
        return combinedContext.contains(file);
    }

    private boolean hasKeywordOverlap(String issueText, String combinedContext) {
        if (issueText == null || combinedContext == null) return false;

        String[] keywords = extractKeywords(issueText);
        if (keywords.length == 0) return false;

        int matchCount = 0;
        for (String keyword : keywords) {
            if (combinedContext.toLowerCase().contains(keyword.toLowerCase())) {
                matchCount++;
            }
        }

        return (double) matchCount / keywords.length >= PARTIAL_MATCH_THRESHOLD;
    }

    private double calculateConfidence(boolean hasDirectMatch,
                                        boolean hasFileMatch,
                                        boolean hasKeywordOverlap) {
        double score = 0.0;
        if (hasDirectMatch) score += 0.6;
        if (hasFileMatch) score += 0.25;
        if (hasKeywordOverlap) score += 0.15;
        return Math.min(1.0, score);
    }

    private boolean detectHallucinationRisk(String issueText) {
        if (issueText == null) return false;
        String lower = issueText.toLowerCase();
        return HALLUCINATION_PATTERNS.stream().anyMatch(lower::contains);
    }

    private boolean isUnsupportedTopic(String issueText) {
        if (issueText == null) return false;
        String lower = issueText.toLowerCase();
        return UNSUPPORTED_TOPICS.stream().anyMatch(lower::contains);
    }

    private String[] extractKeywords(String text) {
        if (text == null) return new String[0];
        return text.toLowerCase()
                .replaceAll("[^a-zA-Z0-9\\s]", "")
                .split("\\s+");
    }

    private String buildIssueText(AIReviewOutput.ReviewIssue issue) {
        StringBuilder sb = new StringBuilder();
        if (issue.getMessage() != null) sb.append(issue.getMessage()).append(" ");
        if (issue.getSuggestion() != null) sb.append(issue.getSuggestion());
        return sb.toString().strip();
    }

    private String buildCombinedContext(List<RankedRetrievalDTO> context) {
        if (context == null || context.isEmpty()) return "";
        StringBuilder sb = new StringBuilder();
        for (RankedRetrievalDTO ranked : context) {
            if (ranked.getRetrieval() != null && ranked.getRetrieval().hasContent()) {
                sb.append(ranked.getRetrieval().getContent()).append("\n");
            }
        }
        return sb.toString();
    }

    public record GroundingResult(
            List<GroundingValidationDTO> validations,
            int supportedCount,
            int unsupportedCount,
            double supportRatio
    ) {}
}
