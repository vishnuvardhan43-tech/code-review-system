package com.vishnu.code_review_assistant.ai.chunking;

import com.vishnu.code_review_assistant.dto.CodeChangeDTO;
import com.vishnu.code_review_assistant.dto.ai.SemanticChunkDTO;
import com.vishnu.code_review_assistant.github.RepositoryContextService;
import com.vishnu.code_review_assistant.util.TokenEstimator;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Slf4j
@Service
public class SemanticChunkingService {

    private static final Pattern JAVA_METHOD = Pattern.compile(
            "(?:(?:public|private|protected|static|final|synchronized|abstract)\\s+)*(?:<[^>]+>\\s*)?\\w+\\s+(?:\\w+\\s*)\\([^)]*\\)\\s*(?:throws\\s+\\w+(?:\\s*,\\s*\\w+)*)?\\s*\\{",
            Pattern.MULTILINE);
    private static final Pattern JAVA_CLASS = Pattern.compile(
            "(?:public|private|protected|static)?\\s*(?:abstract|final|sealed)?\\s*(?:class|interface|enum|record|@interface)\\s+\\w+(?:<[^>]+>)?(?:\\s+extends\\s+\\w+(?:<[^>]+>)?)?(?:\\s+implements\\s+[^{]+)?\\s*\\{",
            Pattern.MULTILINE);
    private static final Pattern PYTHON_FUNCTION = Pattern.compile(
            "^\\s*def\\s+\\w+\\s*\\([^)]*\\)\\s*(?:->\\s*\\w+(?:\\[.*?])?)?\\s*:",
            Pattern.MULTILINE);
    private static final Pattern PYTHON_CLASS = Pattern.compile(
            "^\\s*class\\s+\\w+(?:\\(.*?\\))?\\s*:",
            Pattern.MULTILINE);
    private static final Pattern JS_FUNCTION = Pattern.compile(
            "(?:^|\\n)\\s*(?:async\\s+)?function\\s+\\w+\\s*\\([^)]*\\)\\s*\\{",
            Pattern.MULTILINE);
    private static final Pattern JS_ARROW = Pattern.compile(
            "(?:^|\\n)\\s*(?:const|let|var)\\s+\\w+\\s*=\\s*(?:async\\s+)?\\([^)]*\\)\\s*(?:=>|=>\\s*\\{)",
            Pattern.MULTILINE);
    private static final Pattern JS_CLASS = Pattern.compile(
            "(?:^|\\n)\\s*class\\s+\\w+(?:\\s+extends\\s+\\w+)?\\s*\\{",
            Pattern.MULTILINE);
    private static final Pattern GO_FUNC = Pattern.compile(
            "(?:^|\\n)\\s*func\\s+(?:\\([^)]*\\)\\s+)?\\w+\\s*\\([^)]*\\)\\s*(?:\\w+)?\\s*\\{",
            Pattern.MULTILINE);
    private static final Pattern GENERIC_LINE = Pattern.compile(
            "(?:^|\\n)\\s*[a-zA-Z_][a-zA-Z0-9_]*\\s*[:(]",
            Pattern.MULTILINE);

    static final int DEFAULT_MAX_CHUNK_SIZE = 1000;
    static final int OVERLAP_LINES = 3;

    private final TokenEstimator tokenEstimator;
    private final RepositoryContextService repositoryContextService;

    public SemanticChunkingService(TokenEstimator tokenEstimator,
                                    RepositoryContextService repositoryContextService) {
        this.tokenEstimator = tokenEstimator;
        this.repositoryContextService = repositoryContextService;
    }

    public List<SemanticChunkDTO> chunkChanges(List<CodeChangeDTO> changes, String repository,
                                                String correlationId) {
        if (changes == null || changes.isEmpty()) {
            return Collections.emptyList();
        }

        List<SemanticChunkDTO> allChunks = new ArrayList<>();

        for (CodeChangeDTO change : changes) {
            if (change.getDiffContent() == null || change.getDiffContent().isBlank()) continue;

            String language = repositoryContextService.detectLanguage(change.getFilePath());
            if (language == null) language = "unknown";

            try {
                List<SemanticChunkDTO> fileChunks = chunkFile(change, language);
                allChunks.addAll(fileChunks);
                log.debug("[{}] Chunked file: {} into {} chunks (language: {})",
                        correlationId, change.getFilePath(), fileChunks.size(), language);
            } catch (Exception e) {
                log.warn("[{}] Chunking failed for {}, falling back to single chunk: {}",
                        correlationId, change.getFilePath(), e.getMessage());
                allChunks.add(createSingleChunk(change, language));
            }
        }

        log.info("[{}] Semantic chunking complete - Files: {}, Chunks: {}",
                correlationId, changes.size(), allChunks.size());
        return allChunks;
    }

    private List<SemanticChunkDTO> chunkFile(CodeChangeDTO change, String language) {
        String content = change.getDiffContent();

        if (content.length() <= DEFAULT_MAX_CHUNK_SIZE) {
            return List.of(createSingleChunk(change, language));
        }

        List<BoundaryMatch> boundaries = findBoundaries(content, language);

        if (boundaries.isEmpty()) {
            return chunkByBlankLines(content, change, language);
        }

        return buildChunksFromBoundaries(content, boundaries, change, language);
    }

    private List<BoundaryMatch> findBoundaries(String content, String language) {
        List<BoundaryMatch> boundaries = new ArrayList<>();

        switch (language) {
            case "Java" -> {
                addMatches(content, JAVA_METHOD, "METHOD", boundaries);
                addMatches(content, JAVA_CLASS, "CLASS", boundaries);
            }
            case "Python" -> {
                addMatches(content, PYTHON_FUNCTION, "METHOD", boundaries);
                addMatches(content, PYTHON_CLASS, "CLASS", boundaries);
            }
            case "JavaScript", "TypeScript" -> {
                addMatches(content, JS_FUNCTION, "METHOD", boundaries);
                addMatches(content, JS_ARROW, "METHOD", boundaries);
                addMatches(content, JS_CLASS, "CLASS", boundaries);
            }
            case "Go" -> {
                addMatches(content, GO_FUNC, "METHOD", boundaries);
            }
            default -> {
                addMatches(content, GENERIC_LINE, "BLOCK", boundaries);
            }
        }

        Collections.sort(boundaries);
        return boundaries;
    }

    private void addMatches(String content, Pattern pattern, String type, List<BoundaryMatch> boundaries) {
        Matcher matcher = pattern.matcher(content);
        while (matcher.find()) {
            int start = matcher.start();
            if (start > 0) start = content.lastIndexOf('\n', start - 1) + 1;
            boundaries.add(new BoundaryMatch(start, type));
        }
    }

    private List<SemanticChunkDTO> buildChunksFromBoundaries(String content, List<BoundaryMatch> boundaries,
                                                              CodeChangeDTO change, String language) {
        List<SemanticChunkDTO> chunks = new ArrayList<>();
        String[] lines = content.split("\n", -1);

        for (int i = 0; i < boundaries.size(); i++) {
            int startLine = lineNumber(content, boundaries.get(i).position);
            int endLine = (i + 1 < boundaries.size())
                    ? lineNumber(content, boundaries.get(i + 1).position) - 1
                    : lines.length;

            int overlapStart = Math.max(0, startLine - OVERLAP_LINES);
            int chunkStartLine = overlapStart > 0 ? overlapStart : startLine;
            int overlapSize = startLine - chunkStartLine;

            StringBuilder chunkContent = new StringBuilder();
            int tokenCount = 0;
            int lineIdx = chunkStartLine;

            while (lineIdx < endLine && lineIdx < lines.length) {
                String line = lines[lineIdx];
                int lineTokens = tokenEstimator.estimate(line + "\n", language);
                if (tokenCount + lineTokens > DEFAULT_MAX_CHUNK_SIZE && tokenCount > 0) {
                    break;
                }
                chunkContent.append(line).append("\n");
                tokenCount += lineTokens;
                lineIdx++;
            }

            if (!chunkContent.isEmpty()) {
                chunks.add(SemanticChunkDTO.builder()
                        .chunkId(UUID.randomUUID().toString())
                        .filePath(change.getFilePath())
                        .startLine(chunkStartLine + 1)
                        .endLine(lineIdx)
                        .chunkType(boundaries.get(i).type)
                        .content(chunkContent.toString().strip())
                        .language(language)
                        .estimatedTokens(tokenEstimator.estimate(chunkContent.toString(), language))
                        .parentFileStatus(change.getStatus())
                        .overlapSize(overlapSize)
                        .build());
            }
        }

        if (chunks.isEmpty()) {
            return List.of(createSingleChunk(change, language));
        }

        return chunks;
    }

    private List<SemanticChunkDTO> chunkByBlankLines(String content, CodeChangeDTO change, String language) {
        List<SemanticChunkDTO> chunks = new ArrayList<>();
        String[] blocks = content.split("\n\\s*\n");
        int lineOffset = 0;

        for (String block : blocks) {
            int blockTokens = tokenEstimator.estimate(block, language);
            if (blockTokens > DEFAULT_MAX_CHUNK_SIZE) {
                int subLines = block.split("\n", -1).length;
                chunks.add(SemanticChunkDTO.builder()
                        .chunkId(UUID.randomUUID().toString())
                        .filePath(change.getFilePath())
                        .startLine(lineOffset + 1)
                        .endLine(lineOffset + subLines)
                        .chunkType("BLOCK")
                        .content(block.length() > 5000 ? block.substring(0, 5000) : block)
                        .language(language)
                        .estimatedTokens(tokenEstimator.estimate(block, language))
                        .parentFileStatus(change.getStatus())
                        .overlapSize(0)
                        .build());
            } else {
                chunks.add(SemanticChunkDTO.builder()
                        .chunkId(UUID.randomUUID().toString())
                        .filePath(change.getFilePath())
                        .startLine(lineOffset + 1)
                        .endLine(lineOffset + block.split("\n", -1).length)
                        .chunkType("BLOCK")
                        .content(block.strip())
                        .language(language)
                        .estimatedTokens(tokenEstimator.estimate(block, language))
                        .parentFileStatus(change.getStatus())
                        .overlapSize(0)
                        .build());
            }
            lineOffset += block.split("\n", -1).length;
        }

        return chunks;
    }

    private SemanticChunkDTO createSingleChunk(CodeChangeDTO change, String language) {
        return SemanticChunkDTO.builder()
                .chunkId(UUID.randomUUID().toString())
                .filePath(change.getFilePath())
                .startLine(1)
                .endLine(change.getDiffContent() != null
                        ? change.getDiffContent().split("\n", -1).length : 0)
                .chunkType("FILE")
                .content(change.getDiffContent() != null ? change.getDiffContent().strip() : "")
                .language(language)
                .estimatedTokens(tokenEstimator.estimate(change.getDiffContent(), language))
                .parentFileStatus(change.getStatus())
                .overlapSize(0)
                .build();
    }

    private int lineNumber(String content, int position) {
        if (position <= 0) return 0;
        String before = content.substring(0, Math.min(position, content.length()));
        return before.split("\n", -1).length - 1;
    }

    private record BoundaryMatch(int position, String type) implements Comparable<BoundaryMatch> {
        @Override
        public int compareTo(BoundaryMatch o) {
            return Integer.compare(this.position, o.position);
        }
    }
}
