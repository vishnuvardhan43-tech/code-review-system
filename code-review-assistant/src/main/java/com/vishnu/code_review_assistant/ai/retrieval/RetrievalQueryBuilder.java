package com.vishnu.code_review_assistant.ai.retrieval;

import com.vishnu.code_review_assistant.ai.prompt.ReviewStrategy;
import com.vishnu.code_review_assistant.dto.ai.RankedChunkDTO;
import com.vishnu.code_review_assistant.dto.ai.SemanticChunkDTO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.Set;

@Slf4j
@Component
public class RetrievalQueryBuilder {

    private static final Map<ReviewStrategy, Set<String>> STRATEGY_EXPANSION_TERMS = Map.of(
            ReviewStrategy.SECURITY_FOCUSED, Set.of(
                    "vulnerability", "injection", "authentication", "authorization",
                    "XSS", "CSRF", "encryption", "secret", "token", "permission",
                    "input validation", "sanitization", "secure", "exploit"
            ),
            ReviewStrategy.PERFORMANCE_FOCUSED, Set.of(
                    "performance", "optimization", "bottleneck", "latency", "throughput",
                    "cache", "N+1", "query optimization", "resource leak", "memory",
                    "concurrency", "async", "pool", "timeout"
            ),
            ReviewStrategy.ARCHITECTURE_FOCUSED, Set.of(
                    "architecture", "coupling", "cohesion", "layering", "dependency",
                    "abstraction", "interface", "pattern", "separation of concerns",
                    "modularity", "extensibility", "API design"
            ),
            ReviewStrategy.MAINTAINABILITY_FOCUSED, Set.of(
                    "maintainability", "complexity", "readability", "duplication",
                    "testability", "naming", "documentation", "error handling",
                    "logging", "observability"
            ),
            ReviewStrategy.QUICK_REVIEW, Set.of(
                    "bug", "correctness", "error", "crash", "data loss",
                    "regression", "null pointer", "exception"
            ),
            ReviewStrategy.FULL_REVIEW, Set.of(
                    "bug", "security", "performance", "maintainability",
                    "best practice", "code review", "anti-pattern"
            )
    );

    private static final Set<String> SECURITY_KEYWORDS = Set.of(
            "auth", "password", "token", "secret", "credential", "encrypt",
            "decrypt", "sql", "injection", "xss", "csrf", "sanitize",
            "permission", "session", "ssl", "tls", "certificate",
            "oauth", "jwt", "cors", "vulnerability"
    );

    public String buildQuery(String baseContext, ReviewStrategy strategy,
                              List<RankedChunkDTO> rankedChunks,
                              String repository,
                              String correlationId) {
        StringBuilder queryBuilder = new StringBuilder();

        queryBuilder.append(baseContext);

        Set<String> expansionTerms = STRATEGY_EXPANSION_TERMS.getOrDefault(strategy,
                STRATEGY_EXPANSION_TERMS.get(ReviewStrategy.FULL_REVIEW));

        queryBuilder.append(" ").append(String.join(" ", expansionTerms));

        if (rankedChunks != null && !rankedChunks.isEmpty()) {
            queryBuilder.append(" ").append(buildChunkContext(rankedChunks));
        }

        if (strategy == ReviewStrategy.SECURITY_FOCUSED) {
            queryBuilder.append(" ").append(buildSecurityContext(baseContext));
        }

        String expandedQuery = queryBuilder.toString().strip();

        log.debug("[{}] Retrieval query built - strategy={}, base={}, expanded={}",
                correlationId, strategy, baseContext.length(), expandedQuery.length());

        return expandedQuery;
    }

    public String buildQuery(String baseContext, ReviewStrategy strategy,
                              String correlationId) {
        return buildQuery(baseContext, strategy, null, null, correlationId);
    }

    private String buildChunkContext(List<RankedChunkDTO> rankedChunks) {
        StringBuilder sb = new StringBuilder();
        for (RankedChunkDTO ranked : rankedChunks) {
            SemanticChunkDTO chunk = ranked.getChunk();
            if (chunk == null) continue;

            sb.append(chunk.getLanguage()).append(" ");
            sb.append(chunk.getChunkType()).append(" ");

            if (ranked.isSecurityRelevant()) {
                sb.append("security relevant ");
            }
        }
        return sb.toString();
    }

    private String buildSecurityContext(String baseContext) {
        StringBuilder sb = new StringBuilder();
        String lower = baseContext.toLowerCase();

        for (String keyword : SECURITY_KEYWORDS) {
            if (lower.contains(keyword)) {
                sb.append(keyword).append(" vulnerability ");
            }
        }

        return sb.toString();
    }
}
