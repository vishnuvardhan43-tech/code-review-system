package com.vishnu.code_review_assistant.integration.repository;

import com.vishnu.code_review_assistant.entity.CodeReviewTask;
import com.vishnu.code_review_assistant.entity.ReviewStatus;
import com.vishnu.code_review_assistant.repository.CodeReviewTaskRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

@DataJpaTest(properties = {
    "spring.datasource.url=jdbc:h2:mem:testdb",
    "spring.datasource.driver-class-name=org.h2.Driver",
    "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect",
    "spring.jpa.hibernate.ddl-auto=create-drop"
})
class CodeReviewTaskRepositoryTest {

    @Autowired
    private CodeReviewTaskRepository repository;

    private CodeReviewTask completedTask;
    private CodeReviewTask failedTask;

    @BeforeEach
    void setUp() {
        repository.deleteAll();

        completedTask = repository.save(CodeReviewTask.builder()
                .webhookEventId("wh-001")
                .prNumber(1)
                .repository("org/repo")
                .branch("main")
                .headSha("abc123")
                .status(ReviewStatus.COMPLETED)
                .retryCount(0)
                .createdAt(LocalDateTime.now().minusHours(2))
                .completedAt(LocalDateTime.now())
                .build());

        failedTask = repository.save(CodeReviewTask.builder()
                .webhookEventId("wh-002")
                .prNumber(2)
                .repository("org/repo")
                .branch("feature")
                .status(ReviewStatus.FAILED)
                .errorMessage("Ollama timeout")
                .retryCount(2)
                .createdAt(LocalDateTime.now().minusHours(1))
                .build());

        repository.save(CodeReviewTask.builder()
                .webhookEventId("wh-003")
                .prNumber(3)
                .repository("other/org")
                .status(ReviewStatus.PROCESSING)
                .retryCount(0)
                .createdAt(LocalDateTime.now())
                .build());
    }

    @Test
    void shouldFindByWebhookEventId() {
        Optional<CodeReviewTask> found = repository.findByWebhookEventId("wh-001");
        assertTrue(found.isPresent());
        assertEquals(1, found.get().getPrNumber());
    }

    @Test
    void shouldCountByStatus() {
        assertEquals(1, repository.countByStatus(ReviewStatus.COMPLETED));
        assertEquals(1, repository.countByStatus(ReviewStatus.FAILED));
        assertEquals(1, repository.countByStatus(ReviewStatus.PROCESSING));
    }

    @Test
    void shouldFindCompletedTasksBetween() {
        LocalDateTime from = LocalDateTime.now().minusDays(1);
        LocalDateTime to = LocalDateTime.now().plusDays(1);
        Page<CodeReviewTask> page = repository.findCompletedTasksBetween(from, to, PageRequest.of(0, 10));
        assertEquals(1, page.getTotalElements());
    }

    @Test
    void shouldFindDistinctRepositories() {
        assertEquals(2L, repository.countDistinctRepositories());
    }

    @Test
    void shouldFindInProgressTasks() {
        List<CodeReviewTask> inProgress = repository.findInProgressTasks();
        assertEquals(1, inProgress.size());
    }

    @Test
    void shouldFindTasksByRepository() {
        Page<CodeReviewTask> page = repository.findByRepository("org/repo", PageRequest.of(0, 10));
        assertEquals(2, page.getTotalElements());
    }

    @Test
    void shouldFindTopByRepositoryAndPrNumber() {
        Optional<CodeReviewTask> latest = repository
                .findTopByRepositoryAndPrNumberOrderByCreatedAtDesc("org/repo", 1);
        assertTrue(latest.isPresent());
    }

    @Test
    void shouldFindFailedTasksEligibleForRetry() {
        List<CodeReviewTask> retryable = repository
                .findFailedTasksEligibleForRetry(ReviewStatus.FAILED, 3);
        assertEquals(1, retryable.size());
    }

    @Test
    void shouldNotFindFailedTasksExceedingRetries() {
        List<CodeReviewTask> retryable = repository
                .findFailedTasksEligibleForRetry(ReviewStatus.FAILED, 1);
        assertEquals(0, retryable.size());
    }

    @Test
    void shouldPersistAndRetrieveTask() {
        CodeReviewTask saved = repository.save(CodeReviewTask.builder()
                .webhookEventId("wh-004")
                .prNumber(10)
                .repository("new/repo")
                .status(ReviewStatus.RECEIVED)
                .build());

        Optional<CodeReviewTask> found = repository.findById(saved.getId());
        assertTrue(found.isPresent());
        assertEquals(ReviewStatus.RECEIVED, found.get().getStatus());
        assertNotNull(found.get().getCreatedAt());
    }
}
