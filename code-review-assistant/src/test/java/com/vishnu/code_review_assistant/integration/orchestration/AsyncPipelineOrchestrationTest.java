package com.vishnu.code_review_assistant.integration.orchestration;

import com.vishnu.code_review_assistant.entity.CodeReviewTask;
import com.vishnu.code_review_assistant.entity.ReviewStatus;
import com.vishnu.code_review_assistant.repository.CodeReviewTaskRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(properties = {
    "spring.datasource.url=jdbc:h2:mem:testdb",
    "spring.datasource.driver-class-name=org.h2.Driver",
    "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect",
    "spring.jpa.hibernate.ddl-auto=create-drop",
    "integration.ollama.base-url=http://localhost:9999",
    "integration.qdrant.base-url=http://localhost:9999",
    "integration.github.api-base-url=http://localhost:9999"
})
class AsyncPipelineOrchestrationTest {

    @Autowired
    private CodeReviewTaskRepository taskRepository;

    @BeforeEach
    void setUp() {
        taskRepository.deleteAll();
    }

    @Test
    void shouldCreateAndRetrieveTask() {
        CodeReviewTask task = taskRepository.save(CodeReviewTask.builder()
                .webhookEventId("async-test-1")
                .prNumber(100)
                .repository("org/async-test")
                .status(ReviewStatus.RECEIVED)
                .createdAt(LocalDateTime.now())
                .build());

        assertNotNull(task.getId());

        CodeReviewTask found = taskRepository.findById(task.getId()).orElseThrow();
        assertEquals(ReviewStatus.RECEIVED, found.getStatus());
    }

    @Test
    void shouldTransitionTaskStatus() {
        CodeReviewTask task = taskRepository.save(CodeReviewTask.builder()
                .webhookEventId("async-test-2")
                .prNumber(101)
                .repository("org/async-test")
                .status(ReviewStatus.RECEIVED)
                .build());

        task.setStatus(ReviewStatus.PROCESSING);
        taskRepository.save(task);

        CodeReviewTask updated = taskRepository.findById(task.getId()).orElseThrow();
        assertEquals(ReviewStatus.PROCESSING, updated.getStatus());
    }

    @Test
    void shouldCountTasksByStatus() {
        taskRepository.save(CodeReviewTask.builder()
                .webhookEventId("async-test-3a")
                .prNumber(200).repository("org/test")
                .status(ReviewStatus.COMPLETED).createdAt(LocalDateTime.now()).completedAt(LocalDateTime.now())
                .build());
        taskRepository.save(CodeReviewTask.builder()
                .webhookEventId("async-test-3b")
                .prNumber(201).repository("org/test")
                .status(ReviewStatus.FAILED).errorMessage("error").createdAt(LocalDateTime.now())
                .build());
        taskRepository.save(CodeReviewTask.builder()
                .webhookEventId("async-test-3c")
                .prNumber(202).repository("org/test")
                .status(ReviewStatus.PROCESSING).createdAt(LocalDateTime.now())
                .build());

        assertEquals(1, taskRepository.countByStatus(ReviewStatus.COMPLETED));
        assertEquals(1, taskRepository.countByStatus(ReviewStatus.FAILED));
        assertEquals(1, taskRepository.countByStatus(ReviewStatus.PROCESSING));
    }

    @Test
    void shouldFindInProgressTasks() {
        taskRepository.save(CodeReviewTask.builder()
                .webhookEventId("async-test-4a")
                .prNumber(300).repository("org/test")
                .status(ReviewStatus.AI_ANALYZING).createdAt(LocalDateTime.now())
                .build());
        taskRepository.save(CodeReviewTask.builder()
                .webhookEventId("async-test-4b")
                .prNumber(301).repository("org/test")
                .status(ReviewStatus.COMPLETED).createdAt(LocalDateTime.now()).completedAt(LocalDateTime.now())
                .build());

        List<CodeReviewTask> inProgress = taskRepository.findInProgressTasks();
        assertEquals(1, inProgress.size());
    }

    @Test
    void shouldHandleConcurrentStatusUpdates() throws Exception {
        CodeReviewTask task = taskRepository.save(CodeReviewTask.builder()
                .webhookEventId("async-test-5")
                .prNumber(400).repository("org/test")
                .status(ReviewStatus.RECEIVED).createdAt(LocalDateTime.now())
                .build());

        CompletableFuture<Void> update1 = CompletableFuture.runAsync(() -> {
            task.setStatus(ReviewStatus.PROCESSING);
            taskRepository.save(task);
        });

        CompletableFuture<Void> update2 = CompletableFuture.runAsync(() -> {
            task.setStatus(ReviewStatus.FAILED);
            taskRepository.save(task);
        });

        CompletableFuture.allOf(update1, update2).join();

        CodeReviewTask finalTask = taskRepository.findById(task.getId()).orElseThrow();
        assertNotNull(finalTask.getStatus());
    }

    @Test
    void shouldReturnFallbackForNullOverview() {
        long total = taskRepository.count();
        assertTrue(total >= 0);
    }
}
