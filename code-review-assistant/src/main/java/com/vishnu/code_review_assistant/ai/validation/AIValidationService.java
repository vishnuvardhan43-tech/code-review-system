package com.vishnu.code_review_assistant.ai.validation;

import com.vishnu.code_review_assistant.dto.AIReviewOutput;
import com.vishnu.code_review_assistant.dto.ai.ConfidenceScoreDTO;
import com.vishnu.code_review_assistant.dto.ai.GroundingValidationDTO;
import com.vishnu.code_review_assistant.dto.ai.HallucinationRiskDTO;
import com.vishnu.code_review_assistant.dto.ai.RankedChunkDTO;
import com.vishnu.code_review_assistant.dto.ai.RankedRetrievalDTO;
import com.vishnu.code_review_assistant.dto.ai.ValidationResultDTO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

@Slf4j
@Service
public class AIValidationService {

    private final ConfidenceScoringService confidenceScoringService;
    private final HallucinationDetectionService hallucinationDetectionService;
    private final ValidationRuleEngine validationRuleEngine;

    public AIValidationService(ConfidenceScoringService confidenceScoringService,
                                HallucinationDetectionService hallucinationDetectionService,
                                ValidationRuleEngine validationRuleEngine) {
        this.confidenceScoringService = confidenceScoringService;
        this.hallucinationDetectionService = hallucinationDetectionService;
        this.validationRuleEngine = validationRuleEngine;
    }

    public AIReviewValidationResult validate(AIReviewOutput review,
                                              List<GroundingValidationDTO> groundingResults,
                                              List<RankedRetrievalDTO> retrievals,
                                              List<RankedChunkDTO> rankedChunks,
                                              List<String> availableFiles,
                                              String correlationId) {
        if (review == null || review.getIssues() == null || review.getIssues().isEmpty()) {
            return new AIReviewValidationResult(review, List.of(), 0, 0);
        }

        long startTime = System.currentTimeMillis();
        List<ValidationResultDTO> validationResults = new ArrayList<>();
        List<Integer> suppressedIndices = new ArrayList<>();
        int severityDowngrades = 0;

        List<AIReviewOutput.ReviewIssue> filteredIssues = new ArrayList<>();

        for (int i = 0; i < review.getIssues().size(); i++) {
            AIReviewOutput.ReviewIssue issue = review.getIssues().get(i);

            GroundingValidationDTO grounding = groundingResults != null && i < groundingResults.size()
                    ? groundingResults.get(i) : null;

            ConfidenceScoreDTO confidence = confidenceScoringService.scoreIssue(
                    issue, grounding, retrievals, rankedChunks, correlationId);

            HallucinationRiskDTO hallucinationRisk = hallucinationDetectionService.detect(
                    issue, grounding, availableFiles, correlationId);

            ValidationResultDTO validationResult = validationRuleEngine.evaluate(
                    confidence, hallucinationRisk, issue.getSeverity(), correlationId);

            validationResults.add(validationResult);

            if (validationResult.isSuppressed()) {
                suppressedIndices.add(i);
                log.info("[{}] Issue suppressed: '{}' (confidence={}, hallucination={})",
                        correlationId, issue.getMessage(),
                        confidence.getLevel(), hallucinationRisk.getRiskLevel());
                continue;
            }

            if (validationResult.getAction() == ValidationResultDTO.ValidationAction.DOWNGRADE_SEVERITY) {
                issue.setSeverity(validationResult.getAdjustedSeverity());
                severityDowngrades++;
            }

            filteredIssues.add(issue);
        }

        AIReviewOutput validatedReview = AIReviewOutput.builder()
                .summary(review.getSummary())
                .overallScore(review.getOverallScore())
                .strengths(review.getStrengths())
                .concerns(review.getConcerns())
                .issues(filteredIssues)
                .build();

        long duration = System.currentTimeMillis() - startTime;

        log.info("[{}] Validation complete - Issues: {}->{}, Suppressed: {}, Downgrades: {}, Duration: {}ms",
                correlationId, review.getIssues().size(), filteredIssues.size(),
                suppressedIndices.size(), severityDowngrades, duration);

        return new AIReviewValidationResult(
                validatedReview, validationResults, suppressedIndices.size(), severityDowngrades);
    }

    public record AIReviewValidationResult(
            AIReviewOutput validatedReview,
            List<ValidationResultDTO> validationResults,
            int suppressedCount,
            int severityDowngrades
    ) {
        public boolean hasChanges() {
            return suppressedCount > 0 || severityDowngrades > 0;
        }
    }
}
