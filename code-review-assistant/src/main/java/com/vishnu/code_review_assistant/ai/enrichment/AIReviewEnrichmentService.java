package com.vishnu.code_review_assistant.ai.enrichment;

import com.vishnu.code_review_assistant.dto.AIReviewOutput;
import com.vishnu.code_review_assistant.dto.CodeChangeDTO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

@Slf4j
@Service
public class AIReviewEnrichmentService {

    private final CodeContextResolver codeContextResolver;
    private final RemediationSuggestionService remediationSuggestionService;

    public AIReviewEnrichmentService(CodeContextResolver codeContextResolver,
                                      RemediationSuggestionService remediationSuggestionService) {
        this.codeContextResolver = codeContextResolver;
        this.remediationSuggestionService = remediationSuggestionService;
    }

    public EnrichmentResult enrich(AIReviewOutput review,
                                    List<CodeChangeDTO> changes,
                                    String language,
                                    String correlationId) {
        if (review == null || !review.hasIssues()) {
            return new EnrichmentResult(review, List.of(), 0);
        }

        long startTime = System.currentTimeMillis();
        int enrichedCount = 0;

        for (AIReviewOutput.ReviewIssue issue : review.getIssues()) {
            enrichIssue(issue, changes, language);
            enrichedCount++;
        }

        long duration = System.currentTimeMillis() - startTime;
        log.info("[{}] Review enrichment complete - Issues enriched: {}, Duration: {}ms",
                correlationId, enrichedCount, duration);

        return new EnrichmentResult(review, List.of(), enrichedCount);
    }

    private void enrichIssue(AIReviewOutput.ReviewIssue issue,
                              List<CodeChangeDTO> changes,
                              String language) {
        ReviewEnrichmentResultDTO enrichment = buildEnrichment(issue, changes, language);

        if (enrichment.hasCodeContext() && issue.getMessage() != null) {
            String codeRef = "\n[Context at " + issue.getFile() + ":" + issue.getLine() + "]:\n"
                    + enrichment.codeContext();
            issue.setMessage(issue.getMessage() + codeRef);
        }

        if (enrichment.hasRemediation() && issue.getSuggestion() == null) {
            issue.setSuggestion(enrichment.remediationSuggestion());
        } else if (enrichment.hasRemediation()
                && issue.getSuggestion() != null
                && !issue.getSuggestion().contains(enrichment.remediationSuggestion())) {
            issue.setSuggestion(issue.getSuggestion() + " | Tip: " + enrichment.remediationSuggestion());
        }
    }

    private ReviewEnrichmentResultDTO buildEnrichment(AIReviewOutput.ReviewIssue issue,
                                                       List<CodeChangeDTO> changes,
                                                       String language) {
        Optional<String> codeContext = codeContextResolver.resolveCodeContext(
                issue.getFile(), issue.getLine(), changes);

        String remediation = remediationSuggestionService.suggest(
                issue.getCategory(), language);

        return new ReviewEnrichmentResultDTO(
                issue.getFile(),
                issue.getLine(),
                codeContext.orElse(null),
                remediation,
                null,
                buildSummary(codeContext.isPresent(), remediation != null));
    }

    private String buildSummary(boolean hasContext, boolean hasRemediation) {
        StringBuilder sb = new StringBuilder();
        if (hasContext) sb.append("code context added");
        if (hasContext && hasRemediation) sb.append(", ");
        if (hasRemediation) sb.append("remediation suggested");
        return sb.isEmpty() ? "no enrichment" : sb.toString();
    }

    public record EnrichmentResult(
            AIReviewOutput enrichedReview,
            List<ReviewEnrichmentResultDTO> enrichmentDetails,
            int enrichedCount
    ) {}
}
