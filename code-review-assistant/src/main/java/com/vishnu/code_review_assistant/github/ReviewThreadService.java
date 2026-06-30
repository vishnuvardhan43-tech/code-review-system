package com.vishnu.code_review_assistant.github;

import com.vishnu.code_review_assistant.dto.AIReviewOutput;
import com.vishnu.code_review_assistant.dto.github.GitHubReviewThreadDTO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

@Slf4j
@Service
public class ReviewThreadService {

    private final ReviewCommentMapper commentMapper;

    public ReviewThreadService(ReviewCommentMapper commentMapper) {
        this.commentMapper = commentMapper;
    }

    public List<GitHubReviewThreadDTO> organizeInlineComments(AIReviewOutput review, String correlationId) {
        if (review == null || !review.hasIssues()) {
            log.debug("[{}] No issues to organize into inline comments", correlationId);
            return List.of();
        }

        Set<DedupKey> seenDedupKeys = new HashSet<>();
        List<GitHubReviewThreadDTO> comments = new ArrayList<>();

        for (AIReviewOutput.ReviewIssue issue : review.getIssues()) {
            try {
                GitHubReviewThreadDTO comment = commentMapper.mapIssue(issue);
                if (comment == null) {
                    log.debug("[{}] Skipping issue with unmappable location: {}",
                            correlationId, issue.getFile());
                    continue;
                }

                DedupKey key = new DedupKey(comment.getPath(), comment.getLine(), comment.getBody());
                if (seenDedupKeys.contains(key)) {
                    log.debug("[{}] Duplicate inline comment skipped: {}:{}",
                            correlationId, comment.getPath(), comment.getLine());
                    continue;
                }

                seenDedupKeys.add(key);
                comments.add(comment);

            } catch (Exception e) {
                log.warn("[{}] Failed to map issue to inline comment: {}", correlationId, e.getMessage());
            }
        }

        log.info("[{}] Organized {} inline comments from {} issues",
                correlationId, comments.size(),
                review.getIssues() != null ? review.getIssues().size() : 0);

        return comments;
    }

    public int countInlineComments(AIReviewOutput review) {
        if (review == null || !review.hasIssues()) {
            return 0;
        }
        return (int) review.getIssues().stream()
                .filter(i -> i.getFile() != null && !i.getFile().isBlank()
                        && i.getLine() != null && i.getLine() > 0
                        && i.getMessage() != null && !i.getMessage().isBlank())
                .count();
    }

    private static class DedupKey {
        private final String path;
        private final Integer line;
        private final String body;

        DedupKey(String path, Integer line, String body) {
            this.path = path;
            this.line = line;
            this.body = body;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (o == null || getClass() != o.getClass()) return false;
            DedupKey dedupKey = (DedupKey) o;
            return Objects.equals(path, dedupKey.path)
                    && Objects.equals(line, dedupKey.line)
                    && Objects.equals(body, dedupKey.body);
        }

        @Override
        public int hashCode() {
            return Objects.hash(path, line, body);
        }
    }
}
