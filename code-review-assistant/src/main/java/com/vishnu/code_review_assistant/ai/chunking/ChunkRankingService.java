package com.vishnu.code_review_assistant.ai.chunking;

import com.vishnu.code_review_assistant.dto.ai.RankedChunkDTO;
import com.vishnu.code_review_assistant.dto.ai.SemanticChunkDTO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.Comparator;
import java.util.List;
import java.util.Set;

@Slf4j
@Service
public class ChunkRankingService {

    private static final Set<String> SECURITY_KEYWORDS = Set.of(
            "auth", "password", "token", "secret", "credential", "encrypt",
            "decrypt", "sql", "injection", "xss", "csrf", "sanitize",
            "permission", "role", "session", "cookie", "ssl", "tls",
            "certificate", "oauth", "jwt", "api.?key", "cors"
    );

    private static final Set<String> DEPENDENCY_PATTERNS = Set.of(
            "import", "require", "from", "package", "module",
            "dependency", "gradle", "maven", "npm", "pom.xml",
            "build.gradle", "cargo.toml", "go.mod", "requirements.txt"
    );

    private static final double SECURITY_WEIGHT = 0.40;
    private static final double DENSITY_WEIGHT = 0.30;
    private static final double DEPENDENCY_WEIGHT = 0.20;
    private static final double TYPE_WEIGHT = 0.10;

    public List<RankedChunkDTO> rankChunks(List<SemanticChunkDTO> chunks, String correlationId) {
        if (chunks == null || chunks.isEmpty()) {
            return List.of();
        }

        List<RankedChunkDTO> ranked = chunks.stream()
                .map(chunk -> buildRankedChunk(chunk, chunks.size()))
                .sorted(Comparator.comparingDouble(RankedChunkDTO::getRelevanceScore).reversed())
                .toList();

        for (int i = 0; i < ranked.size(); i++) {
            ranked.get(i).setPriorityOrder(i);
        }

        log.debug("[{}] Ranked {} chunks - Top: {} (score: {:.2f})",
                correlationId, ranked.size(),
                !ranked.isEmpty() ? ranked.get(0).getChunk().getFilePath() : "none",
                !ranked.isEmpty() ? ranked.get(0).getRelevanceScore() : 0);

        return ranked;
    }

    private RankedChunkDTO buildRankedChunk(SemanticChunkDTO chunk, int totalChunks) {
        double securityScore = calculateSecurityScore(chunk);
        double densityScore = calculateDensityScore(chunk);
        double dependencyScore = calculateDependencyScore(chunk);
        double typeScore = calculateTypeScore(chunk);

        double relevanceScore = (securityScore * SECURITY_WEIGHT)
                + (densityScore * DENSITY_WEIGHT)
                + (dependencyScore * DEPENDENCY_WEIGHT)
                + (typeScore * TYPE_WEIGHT);

        return RankedChunkDTO.builder()
                .chunk(chunk)
                .relevanceScore(Math.round(relevanceScore * 100.0) / 100.0)
                .changeDensity(densityScore)
                .securityRelevant(securityScore > 0.5)
                .priorityOrder(0)
                .build();
    }

    private double calculateSecurityScore(SemanticChunkDTO chunk) {
        String content = chunk.getContent().toLowerCase();
        long matchCount = SECURITY_KEYWORDS.stream()
                .filter(keyword -> content.contains(keyword.toLowerCase()))
                .count();
        return Math.min(1.0, matchCount / 3.0);
    }

    private double calculateDensityScore(SemanticChunkDTO chunk) {
        if (chunk.getEndLine() <= chunk.getStartLine()) return 0.5;
        int lineCount = chunk.getEndLine() - chunk.getStartLine() + 1;
        String[] lines = chunk.getContent().split("\n", -1);
        int changeLines = 0;
        for (String line : lines) {
            String trimmed = line.strip();
            if (trimmed.startsWith("+") || trimmed.startsWith("-")) {
                changeLines++;
            }
        }
        return Math.min(1.0, (double) changeLines / Math.max(1, lineCount));
    }

    private double calculateDependencyScore(SemanticChunkDTO chunk) {
        String content = chunk.getContent().toLowerCase();
        long matchCount = DEPENDENCY_PATTERNS.stream()
                .filter(pattern -> content.contains(pattern.toLowerCase()))
                .count();
        return Math.min(1.0, matchCount / 2.0);
    }

    private double calculateTypeScore(SemanticChunkDTO chunk) {
        return switch (chunk.getChunkType()) {
            case "CLASS" -> 0.8;
            case "METHOD" -> 0.6;
            case "BLOCK" -> 0.4;
            case "FILE" -> 0.3;
            default -> 0.2;
        };
    }
}
