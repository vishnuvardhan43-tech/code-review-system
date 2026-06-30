package com.vishnu.code_review_assistant.ai.prompt;

import com.vishnu.code_review_assistant.dto.ai.CompressionResultDTO;
import com.vishnu.code_review_assistant.dto.ai.PromptSelectionResultDTO;
import com.vishnu.code_review_assistant.dto.ai.RankedChunkDTO;
import com.vishnu.code_review_assistant.dto.ai.SemanticChunkDTO;
import com.vishnu.code_review_assistant.util.TokenEstimator;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Slf4j
@Service
public class ContextCompressionService {

    private static final double LOW_PRIORITY_THRESHOLD = 0.3;
    private static final double HIGH_DENSITY_THRESHOLD = 0.8;

    private final TokenEstimator tokenEstimator;

    public ContextCompressionService(TokenEstimator tokenEstimator) {
        this.tokenEstimator = tokenEstimator;
    }

    public CompressionResultDTO compress(List<RankedChunkDTO> rankedChunks,
                                          PromptSelectionResultDTO selection,
                                          String correlationId) {
        if (rankedChunks == null || rankedChunks.isEmpty()) {
            return CompressionResultDTO.builder()
                    .originalTokens(0).compressedTokens(0).savedTokens(0)
                    .compressionRatio(0.0).chunks(List.of())
                    .compressionDecisions(List.of()).totalChunksBefore(0).totalChunksAfter(0)
                    .build();
        }

        int originalTokens = rankedChunks.stream()
                .mapToInt(r -> r.getChunk() != null ? r.getChunk().getEstimatedTokens() : 0)
                .sum();

        List<SemanticChunkDTO> compressed = new ArrayList<>();
        List<String> decisions = new ArrayList<>();
        int compressedTokens = 0;

        for (RankedChunkDTO ranked : rankedChunks) {
            SemanticChunkDTO chunk = ranked.getChunk();
            if (chunk == null) continue;

            if (shouldPreserveFull(ranked)) {
                compressed.add(chunk);
                compressedTokens += chunk.getEstimatedTokens();
                decisions.add("PRESERVE: " + chunk.getFilePath() + ":" + chunk.getChunkType()
                        + " (security=" + ranked.isSecurityRelevant()
                        + ", density=" + String.format("%.2f", ranked.getChangeDensity()) + ")");
            } else if (shouldCompress(ranked, selection)) {
                SemanticChunkDTO compressedChunk = compressChunk(chunk, selection);
                compressed.add(compressedChunk);
                compressedTokens += compressedChunk.getEstimatedTokens();
                decisions.add("COMPRESS: " + chunk.getFilePath() + ":" + chunk.getChunkType()
                        + " (" + chunk.getEstimatedTokens() + " → " + compressedChunk.getEstimatedTokens() + " tokens)");
            } else {
                compressed.add(chunk);
                compressedTokens += chunk.getEstimatedTokens();
                decisions.add("KEEP: " + chunk.getFilePath() + ":" + chunk.getChunkType());
            }
        }

        int saved = originalTokens - compressedTokens;
        double ratio = originalTokens > 0 ? (double) saved / originalTokens : 0.0;

        CompressionResultDTO result = CompressionResultDTO.builder()
                .originalTokens(originalTokens)
                .compressedTokens(compressedTokens)
                .savedTokens(saved)
                .compressionRatio(ratio)
                .chunks(compressed)
                .compressionDecisions(decisions)
                .totalChunksBefore(rankedChunks.size())
                .totalChunksAfter(compressed.size())
                .build();

        log.info("[{}] Compression complete - {} (level={})",
                correlationId, result.getSummary(), selection.getCompressionLevel());

        if (log.isDebugEnabled()) {
            for (String decision : decisions) {
                log.debug("[{}] Compression decision: {}", correlationId, decision);
            }
        }

        return result;
    }

    private boolean shouldPreserveFull(RankedChunkDTO ranked) {
        if (ranked.isSecurityRelevant()) return true;
        if (ranked.getChangeDensity() >= HIGH_DENSITY_THRESHOLD) return true;

        SemanticChunkDTO chunk = ranked.getChunk();
        if (chunk == null) return false;
        return "CLASS".equals(chunk.getChunkType());
    }

    private boolean shouldCompress(RankedChunkDTO ranked, PromptSelectionResultDTO selection) {
        if (selection.getCompressionLevel() == PromptSelectionResultDTO.CompressionLevel.NONE) {
            return false;
        }

        if (shouldPreserveFull(ranked)) return false;

        if (selection.getCompressionLevel() == PromptSelectionResultDTO.CompressionLevel.AGGRESSIVE) {
            return ranked.getRelevanceScore() < LOW_PRIORITY_THRESHOLD
                    || "BLOCK".equals(ranked.getChunk().getChunkType());
        }

        return ranked.getRelevanceScore() < LOW_PRIORITY_THRESHOLD;
    }

    private SemanticChunkDTO compressChunk(SemanticChunkDTO chunk, PromptSelectionResultDTO selection) {
        String originalContent = chunk.getContent();
        String[] lines = originalContent.split("\n", -1);

        if (lines.length <= 3) {
            return chunk;
        }

        int changeLines = 0;
        StringBuilder summary = new StringBuilder();
        summary.append("[Summarized] ").append(chunk.getChunkType())
                .append(" (").append(chunk.getStartLine()).append("-").append(chunk.getEndLine())
                .append(") — ").append(lines.length).append(" lines");

        for (String line : lines) {
            String trimmed = line.strip();
            if (trimmed.startsWith("+") || trimmed.startsWith("-")) {
                changeLines++;
                if (changeLines <= 3) {
                    summary.append("\n").append(line);
                }
            }
        }

        if (changeLines > 3) {
            summary.append("\n... (+").append(changeLines - 3).append(" more changed lines)");
        }

        String compressedContent = summary.toString();
        int compressedTokens = tokenEstimator.estimate(compressedContent, chunk.getLanguage());

        SemanticChunkDTO compressed = SemanticChunkDTO.builder()
                .chunkId(chunk.getChunkId())
                .filePath(chunk.getFilePath())
                .startLine(chunk.getStartLine())
                .endLine(chunk.getEndLine())
                .chunkType(chunk.getChunkType())
                .content(compressedContent)
                .language(chunk.getLanguage())
                .estimatedTokens(compressedTokens)
                .parentFileStatus(chunk.getParentFileStatus())
                .overlapSize(chunk.getOverlapSize())
                .build();

        return compressed;
    }
}
