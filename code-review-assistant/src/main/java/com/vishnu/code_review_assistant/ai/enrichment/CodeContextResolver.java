package com.vishnu.code_review_assistant.ai.enrichment;

import com.vishnu.code_review_assistant.dto.CodeChangeDTO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;

@Slf4j
@Component
public class CodeContextResolver {

    private static final int CONTEXT_LINES_BEFORE = 2;
    private static final int CONTEXT_LINES_AFTER = 2;

    public Optional<String> resolveCodeContext(String filePath, Integer line,
                                                List<CodeChangeDTO> changes) {
        if (filePath == null || filePath.isBlank() || changes == null || changes.isEmpty()) {
            return Optional.empty();
        }

        CodeChangeDTO change = findChange(changes, filePath);
        if (change == null) {
            return Optional.empty();
        }

        String diffContent = change.getDiffContent();
        if (diffContent == null || diffContent.isBlank()) {
            return Optional.empty();
        }

        return Optional.ofNullable(extractContext(diffContent, line));
    }

    private String extractContext(String diffContent, Integer targetLine) {
        String[] lines = diffContent.split("\n", -1);
        if (targetLine == null || targetLine < 1 || targetLine > lines.length) {
            return null;
        }

        int start = Math.max(0, targetLine - 1 - CONTEXT_LINES_BEFORE);
        int end = Math.min(lines.length, targetLine + CONTEXT_LINES_AFTER);

        StringBuilder context = new StringBuilder();
        for (int i = start; i < end; i++) {
            String prefix = (i == targetLine - 1) ? "→ " : "  ";
            context.append(prefix).append(lines[i]).append("\n");
        }

        return context.toString();
    }

    private CodeChangeDTO findChange(List<CodeChangeDTO> changes, String filePath) {
        for (CodeChangeDTO change : changes) {
            if (filePath.equals(change.getFilePath())) {
                return change;
            }
        }
        return null;
    }
}
