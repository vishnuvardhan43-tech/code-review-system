package com.vishnu.code_review_assistant;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest(properties = {
    "spring.datasource.url=jdbc:h2:mem:testdb;DB_CLOSE_DELAY=-1",
    "spring.datasource.driver-class-name=org.h2.Driver",
    "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect",
    "spring.jpa.hibernate.ddl-auto=create-drop",
    "integration.ollama.base-url=http://localhost:19999",
    "integration.qdrant.base-url=http://localhost:19999",
    "integration.github.api-base-url=http://localhost:19999"
})
@ActiveProfiles("test")
class CodeReviewAssistantApplicationTests {

    @Test
    void contextLoads() {
    }
}
