package com.vishnu.code_review_assistant.util;

import com.vishnu.code_review_assistant.dto.CodeChangeDTO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Slf4j
@Component
public class DiffParser {

    private static final Pattern FILE_HEADER = Pattern.compile(
            "^diff --git a/(.*) b/(.*)$", Pattern.MULTILINE);
    private static final Pattern HUNK_HEADER = Pattern.compile(
            "^@@ -(\\d+),?(\\d*) \\+(\\d+),?(\\d*) @@.*$", Pattern.MULTILINE);
    private static final Pattern BINARY_FILE = Pattern.compile(
            "^Binary files a/.* and b/.* differ$", Pattern.MULTILINE);
    private static final Pattern NEW_FILE_MODE = Pattern.compile(
            "^new file mode \\d+$", Pattern.MULTILINE);
    private static final Pattern DELETED_FILE_MODE = Pattern.compile(
            "^deleted file mode \\d+$", Pattern.MULTILINE);

    public List<CodeChangeDTO> parse(String unifiedDiff) {
        if (unifiedDiff == null || unifiedDiff.isBlank()) {
            return List.of();
        }

        List<CodeChangeDTO> changes = new ArrayList<>();
        String[] fileDiffs = unifiedDiff.split("(?=^diff --git )");

        for (String fileDiff : fileDiffs) {
            if (fileDiff.isBlank()) continue;

            try {
                CodeChangeDTO change = parseFileDiff(fileDiff.stripTrailing());
                if (change != null) {
                    changes.add(change);
                }
            } catch (Exception e) {
                log.warn("Failed to parse diff entry: {}", e.getMessage());
            }
        }

        log.debug("Parsed {} file changes from diff", changes.size());
        return changes;
    }

    private CodeChangeDTO parseFileDiff(String fileDiff) {
        Matcher headerMatcher = FILE_HEADER.matcher(fileDiff);
        if (!headerMatcher.find()) {
            return null;
        }

        String newFilePath = headerMatcher.group(2);

        boolean isNewFile = NEW_FILE_MODE.matcher(fileDiff).find();
        boolean isDeletedFile = DELETED_FILE_MODE.matcher(fileDiff).find();
        boolean isBinary = BINARY_FILE.matcher(fileDiff).find();

        if (isBinary) {
            return buildChange(newFilePath, "modified", 0, 0, "[Binary file]", List.of());
        }

        String status = isNewFile ? "added" : isDeletedFile ? "deleted" : "modified";

        List<CodeChangeDTO.LineChangeDTO> lineChanges = new ArrayList<>();
        int additions = 0;
        int deletions = 0;

        Matcher hunkMatcher = HUNK_HEADER.matcher(fileDiff);
        int lastEnd = 0;

        while (hunkMatcher.find()) {
            int hunkStart = hunkMatcher.start();
            if (lastEnd > 0 && hunkStart > lastEnd) {
                String between = fileDiff.substring(lastEnd, hunkStart);
                for (String line : between.split("\n")) {
                    String trimmed = line.stripTrailing();
                    if (!trimmed.isEmpty() && !trimmed.startsWith("---") && !trimmed.startsWith("+++")) {
                        lineChanges.add(CodeChangeDTO.LineChangeDTO.builder()
                                .changeType("context")
                                .content(trimmed)
                                .build());
                    }
                }
            }
            lastEnd = hunkMatcher.end();

            String hunkContent = extractHunkContent(fileDiff, hunkMatcher.end());
            String[] hunkLines = hunkContent.split("\n", -1);

            int oldLineNum = parseIntOrDefault(hunkMatcher.group(1), 0);
            int newLineNum = parseIntOrDefault(hunkMatcher.group(3), 0);

            for (String line : hunkLines) {
                if (line.isEmpty()) continue;

                char prefix = line.charAt(0);
                String content = line.length() > 1 ? line.substring(1) : "";

                switch (prefix) {
                    case '+' -> {
                        lineChanges.add(CodeChangeDTO.LineChangeDTO.builder()
                                .newLineNumber(newLineNum)
                                .changeType("added")
                                .content(content)
                                .build());
                        additions++;
                        newLineNum++;
                    }
                    case '-' -> {
                        lineChanges.add(CodeChangeDTO.LineChangeDTO.builder()
                                .oldLineNumber(oldLineNum)
                                .changeType("removed")
                                .content(content)
                                .build());
                        deletions++;
                        oldLineNum++;
                    }
                    default -> {
                        lineChanges.add(CodeChangeDTO.LineChangeDTO.builder()
                                .newLineNumber(newLineNum)
                                .oldLineNumber(oldLineNum)
                                .changeType("context")
                                .content(content)
                                .build());
                        oldLineNum++;
                        newLineNum++;
                    }
                }
            }
        }

        String diffContent = extractDiffContent(fileDiff);

        return buildChange(newFilePath, status, additions, deletions, diffContent, lineChanges);
    }

    private CodeChangeDTO buildChange(String filePath, String status,
                                      int additions, int deletions,
                                      String diffContent,
                                      List<CodeChangeDTO.LineChangeDTO> lineChanges) {
        CodeChangeDTO. CodeChangeDTOBuilder builder = CodeChangeDTO.builder()
                .filePath(filePath)
                .status(status)
                .additions(additions)
                .deletions(deletions)
                .diffContent(diffContent)
                .lineChanges(lineChanges);

        return builder.build();
    }

    private String extractHunkContent(String fileDiff, int startPos) {
        int nextHunk = fileDiff.indexOf("\n@@ ", startPos);
        if (nextHunk == -1) {
            return fileDiff.substring(startPos);
        }
        return fileDiff.substring(startPos, nextHunk);
    }

    private String extractDiffContent(String fileDiff) {
        int hunkStart = fileDiff.indexOf("@@ ");
        if (hunkStart == -1) return "";
        return fileDiff.substring(hunkStart).strip();
    }

    private int parseIntOrDefault(String value, int defaultValue) {
        if (value == null || value.isEmpty()) return defaultValue;
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }
}
