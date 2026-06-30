package com.vishnu.code_review_assistant.unit.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.vishnu.code_review_assistant.dto.AIReviewOutput;
import com.vishnu.code_review_assistant.service.ReviewGenerationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ReviewGenerationServiceTest {

    private ReviewGenerationService service;
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        objectMapper.findAndRegisterModules();
        service = new ReviewGenerationService(objectMapper);
    }

    @Test
    void shouldParseValidJsonResponse() {
        String json = """
                {
                    "summary": "Code review summary",
                    "overallScore": 7.5,
                    "strengths": ["Good naming"],
                    "concerns": ["Missing tests"],
                    "issues": [
                        {
                            "severity": "major",
                            "category": "bug",
                            "file": "src/App.java",
                            "line": 42,
                            "message": "Potential NPE",
                            "suggestion": "Add null check"
                        }
                    ]
                }
                """;
        AIReviewOutput result = service.parseAndValidate(json, "corr-1");
        assertTrue(result.isValid());
        assertEquals(7.5, result.getOverallScore());
        assertEquals(1, result.getIssues().size());
        assertEquals("src/App.java", result.getIssues().get(0).getFile());
    }

    @Test
    void shouldParseJsonInCodeBlock() {
        String response = "Here is the review:\n```json\n{\"summary\":\"Review\",\"overallScore\":8.0}\n```";
        AIReviewOutput result = service.parseAndValidate(response, "corr-1");
        assertTrue(result.isValid());
        assertEquals(8.0, result.getOverallScore());
    }

    @Test
    void shouldReturnFallbackForEmptyResponse() {
        AIReviewOutput result = service.parseAndValidate("", "corr-1");
        assertEquals(0.0, result.getOverallScore());
        assertTrue(result.getSummary().contains("Empty response"));
    }

    @Test
    void shouldReturnFallbackForNullResponse() {
        AIReviewOutput result = service.parseAndValidate(null, "corr-1");
        assertEquals(0.0, result.getOverallScore());
        assertTrue(result.getSummary().contains("Empty response"));
    }

    @Test
    void shouldReturnFallbackForNoJson() {
        AIReviewOutput result = service.parseAndValidate("This is not valid JSON", "corr-1");
        assertEquals(0.0, result.getOverallScore());
        assertTrue(result.getSummary().contains("Could not parse"));
    }

    @Test
    void shouldReturnPartialReviewForMissingFields() {
        String json = "{\"summary\":\"Partial\",\"issues\":[{\"severity\":\"major\",\"category\":\"bug\",\"file\":\"src/A.java\",\"line\":1,\"message\":\"test\"}]}";
        AIReviewOutput result = service.parseAndValidate(json, "corr-1");
        assertNotNull(result);
        assertTrue(result.hasIssues());
    }

    @Test
    void shouldReturnNullForParseRawInvalid() {
        assertNull(service.parseRawResponse("not json"));
    }

    @Test
    void shouldReturnNullForParseRawNull() {
        assertNull(service.parseRawResponse(null));
    }

    @Test
    void shouldFormatReviewComment() {
        AIReviewOutput review = AIReviewOutput.builder()
                .summary("Good review")
                .overallScore(8.0)
                .strengths(List.of("Clean code"))
                .concerns(List.of("Add tests"))
                .issues(List.of())
                .build();
        String comment = service.formatReviewComment(review, "corr-1");
        assertTrue(comment.contains("8.0"));
        assertTrue(comment.contains("Good review"));
    }
}
