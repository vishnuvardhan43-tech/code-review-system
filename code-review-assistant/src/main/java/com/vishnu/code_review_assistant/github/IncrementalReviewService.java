package com.vishnu.code_review_assistant.github;

import com.vishnu.code_review_assistant.dto.CodeChangeDTO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Slf4j
@Component
public class IncrementalReviewService {

    public List<CodeChangeDTO> filterChanges(List<CodeChangeDTO> allChanges,
                                              SyncContext syncContext,
                                              String correlationId) {
        if (allChanges == null || allChanges.isEmpty()) {
            return Collections.emptyList();
        }

        if (syncContext == null || syncContext.isFullReview()) {
            log.debug("[{}] Full review — processing all {} files", correlationId, allChanges.size());
            return allChanges;
        }

        Set<String> changedFiles = syncContext.getChangedFiles();
        if (changedFiles == null || changedFiles.isEmpty()) {
            log.warn("[{}] Incremental sync with no changed files — falling back to full review",
                    correlationId);
            return allChanges;
        }

        List<CodeChangeDTO> filtered = allChanges.stream()
                .filter(change -> changedFiles.contains(change.getFilePath()))
                .collect(Collectors.toList());

        int skipped = allChanges.size() - filtered.size();
        log.info("[{}] Incremental filter - Input: {}, Output: {}, Skipped: {}",
                correlationId, allChanges.size(), filtered.size(), skipped);

        return filtered;
    }

    public int estimateTokenSavings(List<CodeChangeDTO> allChanges,
                                     List<CodeChangeDTO> filteredChanges) {
        int totalDiff = allChanges.stream()
                .mapToInt(c -> c.getDiffContent() != null ? c.getDiffContent().length() : 0)
                .sum();
        int filteredDiff = filteredChanges.stream()
                .mapToInt(c -> c.getDiffContent() != null ? c.getDiffContent().length() : 0)
                .sum();
        return (totalDiff - filteredDiff) / 4;
    }

    public boolean shouldFallbackToFullReview(SyncContext syncContext) {
        return syncContext == null
                || syncContext.isFullReview()
                || syncContext.getChangedFiles() == null
                || syncContext.getChangedFiles().isEmpty();
    }
}
