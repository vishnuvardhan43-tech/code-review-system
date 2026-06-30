package com.vishnu.code_review_assistant.unit.ai;

import com.vishnu.code_review_assistant.ai.prompt.ReviewStrategy;
import com.vishnu.code_review_assistant.ai.prompt.ReviewStrategyEngine;
import com.vishnu.code_review_assistant.dto.CodeChangeDTO;
import com.vishnu.code_review_assistant.dto.ai.RankedChunkDTO;
import com.vishnu.code_review_assistant.dto.ai.SemanticChunkDTO;
import com.vishnu.code_review_assistant.github.RepositoryContext;
import com.vishnu.code_review_assistant.github.RepositoryContextService;
import com.vishnu.code_review_assistant.github.SyncContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ReviewStrategyEngineTest {

    @Mock
    private RepositoryContextService repositoryContextService;

    private ReviewStrategyEngine engine;

    @BeforeEach
    void setUp() {
        when(repositoryContextService.getContext(any())).thenReturn(
                RepositoryContext.defaults("org/repo"));
        engine = new ReviewStrategyEngine(repositoryContextService);
    }

    @Test
    void shouldReturnFullReviewForNoChanges() {
        ReviewStrategy strategy = engine.select(List.of(), null, "repo", null, "corr-1");
        assertEquals(ReviewStrategy.FULL_REVIEW, strategy);
    }

    @Test
    void shouldReturnSecurityForSecurityChunk() {
        RankedChunkDTO securityChunk = createRankedChunk("src/main/java/AuthService.java", 0.9, "Java", 0);
        securityChunk.setSecurityRelevant(true);
        List<CodeChangeDTO> changes = List.of(createChange("src/main/java/AuthService.java", "added", 10, 0));
        ReviewStrategy strategy = engine.select(changes, List.of(securityChunk), "repo", null, "corr-1");
        assertEquals(ReviewStrategy.SECURITY_FOCUSED, strategy);
    }

    @Test
    void shouldReturnFullAsDefault() {
        List<CodeChangeDTO> changes = List.of(
                createChange("file1.java", "modified", 15, 5),
                createChange("file2.java", "modified", 20, 3)
        );
        ReviewStrategy strategy = engine.select(changes,
                List.of(createRankedChunk("file1.java", 0.5, "Java", 15)),
                "org/repo", null, "corr-1");
        assertEquals(ReviewStrategy.FULL_REVIEW, strategy);
    }

    @Test
    void shouldReturnArchitectureForLargeChanges() {
        List<CodeChangeDTO> changes = mockChanges(25);
        ReviewStrategy strategy = engine.select(changes,
                List.of(createRankedChunk("file1.java", 0.5, "Java", 25)),
                "org/repo", null, "corr-1");
        assertTrue(strategy == ReviewStrategy.ARCHITECTURE_FOCUSED
                || strategy == ReviewStrategy.MAINTAINABILITY_FOCUSED);
    }

    private RankedChunkDTO createRankedChunk(String file, double relevance, String lang, int lines) {
        SemanticChunkDTO chunk = new SemanticChunkDTO();
        chunk.setFilePath(file);
        chunk.setLanguage(lang);
        chunk.setStartLine(1);
        chunk.setEndLine(lines);
        chunk.setContent("content");
        chunk.setChunkType("CLASS");
        RankedChunkDTO dto = new RankedChunkDTO();
        dto.setChunk(chunk);
        dto.setRelevanceScore(relevance);
        return dto;
    }

    private CodeChangeDTO createChange(String file, String status, int adds, int dels) {
        CodeChangeDTO dto = new CodeChangeDTO();
        dto.setFilePath(file);
        dto.setStatus(status);
        dto.setAdditions(adds);
        dto.setDeletions(dels);
        dto.setDiffContent("diff content");
        return dto;
    }

    private List<CodeChangeDTO> mockChanges(int count) {
        return java.util.stream.IntStream.range(0, count)
                .mapToObj(i -> createChange("file" + i + ".java", "modified", 10, 2))
                .toList();
    }
}
