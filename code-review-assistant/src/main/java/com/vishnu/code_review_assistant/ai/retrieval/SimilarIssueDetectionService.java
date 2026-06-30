package com.vishnu.code_review_assistant.ai.retrieval;

import com.vishnu.code_review_assistant.dto.ai.RankedRetrievalDTO;
import com.vishnu.code_review_assistant.dto.ai.RetrievalResultDTO;
import com.vishnu.code_review_assistant.dto.ai.SimilarIssueDTO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Slf4j
@Service
public class SimilarIssueDetectionService {

    private static final double CONTENT_SIMILARITY_THRESHOLD = 0.85;
    private static final int MIN_CONTENT_LENGTH = 20;

    public DedupResult deduplicate(List<RankedRetrievalDTO> ranked, String correlationId) {
        if (ranked == null || ranked.isEmpty()) {
            return new DedupResult(List.of(), List.of(), 0, 0);
        }

        long startTime = System.currentTimeMillis();
        List<RankedRetrievalDTO> deduplicated = new ArrayList<>();
        List<SimilarIssueDTO> detectedPatterns = new ArrayList<>();
        Set<String> seenHashes = new HashSet<>();
        Map<String, List<RankedRetrievalDTO>> duplicateGroups = new HashMap<>();
        int suppressedCount = 0;

        for (RankedRetrievalDTO rankedResult : ranked) {
            RetrievalResultDTO retrieval = rankedResult.getRetrieval();
            if (retrieval == null || !retrieval.hasContent()) continue;

            String contentHash = computeContentSignature(retrieval.getContent());

            if (seenHashes.contains(contentHash)) {
                rankedResult.setDuplicate(true);
                rankedResult.setDuplicateGroupId(contentHash);
                duplicateGroups.computeIfAbsent(contentHash, k -> new ArrayList<>())
                        .add(rankedResult);
                suppressedCount++;
                continue;
            }

            String nearDupId = findNearDuplicate(contentHash, seenHashes, retrieval.getContent());
            if (nearDupId != null) {
                rankedResult.setDuplicate(true);
                rankedResult.setDuplicateGroupId(nearDupId);
                duplicateGroups.computeIfAbsent(nearDupId, k -> new ArrayList<>())
                        .add(rankedResult);
                suppressedCount++;
                continue;
            }

            seenHashes.add(contentHash);
            deduplicated.add(rankedResult);
        }

        for (Map.Entry<String, List<RankedRetrievalDTO>> group : duplicateGroups.entrySet()) {
            if (group.getValue().size() >= 2) {
                SimilarIssueDTO pattern = buildPattern(group.getValue());
                detectedPatterns.add(pattern);
            }
        }

        long duration = System.currentTimeMillis() - startTime;

        log.info("[{}] Dedup complete - Input: {}, Output: {}, Suppressed: {}, Patterns: {}, Duration: {}ms",
                correlationId, ranked.size(), deduplicated.size(), suppressedCount,
                detectedPatterns.size(), duration);

        return new DedupResult(deduplicated, detectedPatterns, suppressedCount, duration);
    }

    private String computeContentSignature(String content) {
        if (content == null || content.length() < MIN_CONTENT_LENGTH) return content;

        String normalized = content.toLowerCase()
                .replaceAll("\\s+", " ")
                .replaceAll("\\d+", "#")
                .strip();

        int length = Math.min(normalized.length(), 200);
        return normalized.substring(0, length);
    }

    private String findNearDuplicate(String contentHash, Set<String> seenHashes, String content) {
        if (content == null || content.length() < MIN_CONTENT_LENGTH) return null;

        String normalized = content.toLowerCase().replaceAll("\\s+", " ").strip();

        for (String seen : seenHashes) {
            double similarity = computeSimilarity(normalized, seen);
            if (similarity >= CONTENT_SIMILARITY_THRESHOLD) {
                return seen;
            }
        }
        return null;
    }

    private double computeSimilarity(String a, String b) {
        if (a == null || b == null) return 0.0;
        if (a.equals(b)) return 1.0;

        int maxLen = Math.max(a.length(), b.length());
        if (maxLen == 0) return 1.0;

        int distance = levenshteinDistance(a, b);
        return 1.0 - ((double) distance / maxLen);
    }

    private int levenshteinDistance(String a, String b) {
        if (a.length() < b.length()) {
            String temp = a; a = b; b = temp;
        }

        int[] costs = new int[b.length() + 1];
        for (int i = 0; i <= b.length(); i++) costs[i] = i;

        for (int i = 1; i <= a.length(); i++) {
            costs[0] = i;
            int nw = i - 1;
            for (int j = 1; j <= b.length(); j++) {
                int cj = Math.min(1 + Math.min(costs[j], costs[j - 1]),
                        a.charAt(i - 1) == b.charAt(j - 1) ? nw : nw + 1);
                nw = costs[j];
                costs[j] = cj;
            }
        }

        return costs[b.length()];
    }

    private SimilarIssueDTO buildPattern(List<RankedRetrievalDTO> group) {
        RankedRetrievalDTO best = group.stream()
                .max(Comparator.comparingDouble(RankedRetrievalDTO::getRelevanceScore))
                .orElse(group.get(0));

        Set<String> files = new HashSet<>();
        Set<String> prs = new HashSet<>();
        double totalSeverity = 0.0;

        for (RankedRetrievalDTO r : group) {
            RetrievalResultDTO ret = r.getRetrieval();
            if (ret != null) {
                if (ret.getContent() != null) {
                    files.add(extractFileReferences(ret.getContent()));
                }
                if (ret.getPrNumber() != null) {
                    prs.add("PR #" + ret.getPrNumber());
                }
                totalSeverity += r.getSeverityWeight();
            }
        }

        return SimilarIssueDTO.builder()
                .patternId("pattern-" + best.getRetrieval().getId())
                .patternType(best.getRetrieval().getStrategy() != null
                        ? best.getRetrieval().getStrategy() : "recurring")
                .description(extractPatternDescription(best))
                .occurrenceCount(group.size())
                .associatedFiles(new ArrayList<>(files))
                .previousPRs(new ArrayList<>(prs))
                .averageSeverity(totalSeverity / group.size())
                .recurring(group.size() > 2)
                .build();
    }

    private String extractFileReferences(String content) {
        if (content == null) return "unknown";
        String[] lines = content.split("\n");
        for (String line : lines) {
            if (line.contains(".java") || line.contains(".py")
                    || line.contains(".js") || line.contains(".ts")) {
                return line.strip();
            }
        }
        return "unknown";
    }

    private String extractPatternDescription(RankedRetrievalDTO best) {
        RetrievalResultDTO ret = best.getRetrieval();
        if (ret == null || ret.getContent() == null) return "recurring issue pattern";

        String content = ret.getContent();
        int endIdx = Math.min(content.length(), 150);
        return content.substring(0, endIdx).strip();
    }

    public record DedupResult(
            List<RankedRetrievalDTO> deduplicated,
            List<SimilarIssueDTO> patterns,
            int suppressedCount,
            long durationMs
    ) {}
}
