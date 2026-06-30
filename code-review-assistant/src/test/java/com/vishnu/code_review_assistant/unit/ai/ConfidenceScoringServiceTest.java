package com.vishnu.code_review_assistant.unit.ai;

import com.vishnu.code_review_assistant.ai.validation.ConfidenceScoringService;
import com.vishnu.code_review_assistant.dto.AIReviewOutput;
import com.vishnu.code_review_assistant.dto.ai.ConfidenceScoreDTO;
import com.vishnu.code_review_assistant.dto.ai.GroundingValidationDTO;
import com.vishnu.code_review_assistant.dto.ai.RankedChunkDTO;
import com.vishnu.code_review_assistant.dto.ai.RankedRetrievalDTO;
import com.vishnu.code_review_assistant.dto.ai.RetrievalResultDTO;
import com.vishnu.code_review_assistant.dto.ai.SemanticChunkDTO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ConfidenceScoringServiceTest {

    private ConfidenceScoringService service;

    @BeforeEach
    void setUp() {
        service = new ConfidenceScoringService();
    }

    @Test
    void shouldScoreHighForFullySupportedIssue() {
        AIReviewOutput.ReviewIssue issue = createIssue("security", "critical", "src/Auth.java");
        GroundingValidationDTO grounding = createGrounding(GroundingValidationDTO.ValidationStatus.SUPPORTED);
        List<RankedRetrievalDTO> retrievals = List.of(createRetrieval("src/Auth.java", 0.85));
        List<RankedChunkDTO> chunks = List.of(createChunk("src/Auth.java", 0.9));

        ConfidenceScoreDTO result = service.scoreIssue(issue, grounding, retrievals, chunks, "corr-1");

        assertAll(
                () -> assertTrue(result.getOverallScore() >= 0.70, "Expected HIGH: " + result.getOverallScore()),
                () -> assertEquals("HIGH", result.getLevel()),
                () -> assertTrue(result.getGroundingStrength() > 0.8)
        );
    }

    @Test
    void shouldScoreLowForUnsupportedIssue() {
        AIReviewOutput.ReviewIssue issue = createIssue("style", "info", "src/Unknown.java");
        GroundingValidationDTO grounding = createGrounding(GroundingValidationDTO.ValidationStatus.UNSUPPORTED);

        ConfidenceScoreDTO result = service.scoreIssue(issue, grounding, List.of(), List.of(), "corr-1");

        assertTrue(result.getOverallScore() <= 0.40, "Expected LOW: " + result.getOverallScore());
        assertEquals("LOW", result.getLevel());
    }

    @Test
    void shouldHandleNullInputsGracefully() {
        ConfidenceScoreDTO result = service.scoreIssue(null, null, null, null, "corr-1");
        assertAll(
                () -> assertNotNull(result),
                () -> assertTrue(result.getOverallScore() > 0),
                () -> assertNotNull(result.getLevel())
        );
    }

    @Test
    void shouldIncludeExplanation() {
        AIReviewOutput.ReviewIssue issue = createIssue("bug", "major", "src/App.java");
        GroundingValidationDTO grounding = createGrounding(GroundingValidationDTO.ValidationStatus.PARTIALLY_SUPPORTED);

        ConfidenceScoreDTO result = service.scoreIssue(issue, grounding, List.of(), List.of(), "corr-1");
        assertNotNull(result.getExplanation());
        assertFalse(result.getExplanation().isBlank());
    }

    private AIReviewOutput.ReviewIssue createIssue(String category, String severity, String file) {
        AIReviewOutput.ReviewIssue issue = new AIReviewOutput.ReviewIssue();
        issue.setCategory(category);
        issue.setSeverity(severity);
        issue.setFile(file);
        issue.setMessage("Test issue");
        return issue;
    }

    private GroundingValidationDTO createGrounding(GroundingValidationDTO.ValidationStatus status) {
        GroundingValidationDTO g = new GroundingValidationDTO();
        g.setStatus(status);
        g.setSupportingEvidence(List.of("evidence1"));
        g.setUnsupportedReason("none");
        return g;
    }

    private RankedRetrievalDTO createRetrieval(String file, double similarity) {
        RetrievalResultDTO retrieval = new RetrievalResultDTO();
        retrieval.setContent("Analysis of " + file + " with security concerns");
        retrieval.setRepository("org/repo");
        retrieval.setScore(similarity);
        retrieval.setRelevanceScore((int) (similarity * 100));

        RankedRetrievalDTO r = new RankedRetrievalDTO();
        r.setRetrieval(retrieval);
        r.setSimilarityScore(similarity);
        r.setRelevanceScore(similarity);
        return r;
    }

    private RankedChunkDTO createChunk(String file, double score) {
        SemanticChunkDTO c = new SemanticChunkDTO();
        c.setFilePath(file);
        c.setLanguage("Java");
        RankedChunkDTO r = new RankedChunkDTO();
        r.setChunk(c);
        r.setRelevanceScore(score);
        return r;
    }
}
