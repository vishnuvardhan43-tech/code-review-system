package com.vishnu.code_review_assistant.controller;

import com.vishnu.code_review_assistant.dto.TriggerReviewRequest;
import com.vishnu.code_review_assistant.dto.TriggerReviewResponse;
import com.vishnu.code_review_assistant.exception.GitHubException;
import com.vishnu.code_review_assistant.service.ManualReviewService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Slf4j
@RestController
@RequestMapping("/reviews")
public class ManualReviewController {

    private final ManualReviewService manualReviewService;

    public ManualReviewController(ManualReviewService manualReviewService) {
        this.manualReviewService = manualReviewService;
    }

    @PostMapping("/trigger")
    public ResponseEntity<?> triggerReview(@RequestBody TriggerReviewRequest request) {
        if (request.getPrUrl() == null || request.getPrUrl().isBlank()) {
            return ResponseEntity.badRequest()
                    .body(new ErrorResponse("PR URL is required"));
        }

        try {
            TriggerReviewResponse response = manualReviewService.triggerReview(request.getPrUrl());
            return ResponseEntity.ok(response);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest()
                    .body(new ErrorResponse(e.getMessage()));
        } catch (GitHubException e) {
            return ResponseEntity.status(HttpStatus.UNPROCESSABLE_ENTITY)
                    .body(new ErrorResponse(e.getMessage()));
        } catch (Exception e) {
            log.error("Error triggering review", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(new ErrorResponse("Failed to trigger review: " + e.getMessage()));
        }
    }

    private record ErrorResponse(String message) {}
}
