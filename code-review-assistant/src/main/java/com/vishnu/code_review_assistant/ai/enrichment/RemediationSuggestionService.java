package com.vishnu.code_review_assistant.ai.enrichment;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.Map;

@Slf4j
@Service
public class RemediationSuggestionService {

    private static final Map<String, Map<String, String>> LANGUAGE_REMEDIATIONS = Map.of(
        "java", Map.of(
            "security", "Use parameterized queries or an ORM to prevent SQL injection. "
                    + "Validate all inputs and use the Principle of Least Privilege.",
            "performance", "Consider using StringBuilder for string concatenation in loops. "
                    + "Use try-with-resources for proper resource management.",
            "bug", "Add null checks and consider using Optional for values that may be absent. "
                    + "Use Objects.requireNonNull() for constructor parameters.",
            "style", "Follow Java naming conventions: camelCase for methods/variables, "
                    + "PascalCase for classes. Use meaningful names.",
            "maintainability", "Extract complex logic into smaller, focused methods. "
                    + "Consider using the Strategy pattern for interchangeable algorithms."
        ),
        "python", Map.of(
            "security", "Use parameterized queries to prevent SQL injection. "
                    + "Validate all inputs with type hints and assertions.",
            "performance", "Use list comprehensions instead of explicit loops where appropriate. "
                    + "Consider generator expressions for large datasets.",
            "bug", "Add type hints and use mypy for static type checking. "
                    + "Handle exceptions with specific exception types.",
            "style", "Follow PEP 8: use snake_case for functions/variables. "
                    + "Keep line length under 79 characters.",
            "maintainability", "Split large modules into focused packages. "
                    + "Use dataclasses for data containers."
        ),
        "javascript", Map.of(
            "security", "Use Content Security Policy headers and sanitize all user inputs. "
                    + "Avoid eval() and innerHTML with untrusted data.",
            "performance", "Debounce rapid event handlers. Use requestAnimationFrame for animations. "
                    + "Consider Web Workers for CPU-intensive tasks.",
            "bug", "Use strict equality (===) to avoid type coercion bugs. "
                    + "Add null/undefined checks before property access.",
            "style", "Use const/let instead of var. Follow consistent brace placement. "
                    + "Use meaningful variable names.",
            "maintainability", "Extract reusable logic into separate modules. "
                    + "Use TypeScript for better type safety."
        ),
        "typescript", Map.of(
            "security", "Sanitize all user inputs. Avoid using 'any' type for external data. "
                    + "Use proper CSP headers.",
            "performance", "Use proper type annotations to avoid runtime type checks. "
                    + "Consider using interfaces over type aliases for object shapes.",
            "bug", "Enable strict mode in tsconfig. Use discriminated unions for state management.",
            "style", "Follow the project's tsconfig strict rules. "
                    + "Use interfaces for object contracts, types for unions.",
            "maintainability", "Use dependency injection for better testability. "
                    + "Extract shared types into a common module."
        ),
        "go", Map.of(
            "security", "Use proper input validation. Be cautious with unsafe operations. "
                    + "Use crypto/rand for security-sensitive random numbers.",
            "performance", "Use sync.Pool for frequently allocated objects. "
                    + "Profile before optimizing; avoid premature optimization.",
            "bug", "Handle all returned errors. Use defer for resource cleanup. "
                    + "Be explicit about goroutine lifecycle management.",
            "style", "Follow gofmt formatting. Use meaningful, concise variable names. "
                    + "Keep interfaces small (1-2 methods preferred).",
            "maintainability", "Organize code by domain, not by layer. "
                    + "Use interfaces to define contracts between packages."
        ),
        "rust", Map.of(
            "security", "Avoid unsafe blocks where possible. Use safe abstractions. "
                    + "Validate all external input at the boundary.",
            "performance", "Use iterators instead of indexing where possible. "
                    + "Consider Box<[T]> over Vec<T> for fixed-size collections.",
            "bug", "Prefer unwrap()/expect() over unsafe unwrapping. "
                    + "Use Result for fallible operations, Option for nullable values.",
            "style", "Follow rustfmt conventions. Use meaningful type names. "
                    + "Prefer impl Trait for simple generic parameters.",
            "maintainability", "Split large modules into focused crates. "
                    + "Document public APIs with doc comments."
        )
    );

    private static final Map<String, String> GENERIC_REMEDIATIONS = Map.of(
        "security", "Validate and sanitize all external inputs. Apply the principle of "
                + "least privilege. Use established security libraries.",
        "performance", "Profile before optimizing. Focus on algorithmic complexity. "
                + "Consider caching frequently computed results.",
        "bug", "Add proper error handling and input validation. "
                + "Write unit tests covering edge cases.",
        "style", "Follow language-specific style guides. Maintain consistent "
                + "naming and formatting throughout the codebase.",
        "maintainability", "Keep functions focused on a single responsibility. "
                + "Add meaningful documentation for complex logic.",
        "architecture", "Apply SOLID principles. Consider design patterns appropriate "
                + "for the problem domain. Maintain clear separation of concerns.",
        "reliability", "Add proper exception handling and retry logic. "
                + "Implement health checks and graceful degradation.",
        "testing", "Add unit tests for core logic. Consider integration tests "
                + "for critical paths. Aim for meaningful coverage, not 100%.",
        "database", "Use indexed queries for frequently accessed data. "
                + "Add connection pooling and proper transaction management."
    );

    public String suggest(String category, String language) {
        if (category == null || category.isBlank()) {
            category = "maintainability";
        }

        String normalizedCategory = normalizeCategory(category);
        String normalizedLanguage = normalizeLanguage(language);

        Map<String, String> languageMap = LANGUAGE_REMEDIATIONS.get(normalizedLanguage);
        if (languageMap != null) {
            String suggestion = languageMap.get(normalizedCategory);
            if (suggestion != null) {
                return suggestion;
            }
        }

        return GENERIC_REMEDIATIONS.getOrDefault(normalizedCategory,
                "Review this code carefully and follow best practices for the technology stack.");
    }

    private String normalizeCategory(String category) {
        if (category == null) return "maintainability";
        String lower = category.toLowerCase();
        if (lower.contains("security") || lower.contains("vuln") || lower.contains("inject")) return "security";
        if (lower.contains("perform") || lower.contains("slow") || lower.contains("optimize")) return "performance";
        if (lower.contains("bug") || lower.contains("error") || lower.contains("crash")) return "bug";
        if (lower.contains("style") || lower.contains("format") || lower.contains("naming")) return "style";
        if (lower.contains("architect") || lower.contains("design") || lower.contains("structur")) return "architecture";
        if (lower.contains("test") || lower.contains("coverage") || lower.contains("assert")) return "testing";
        if (lower.contains("database") || lower.contains("sql") || lower.contains("query")) return "database";
        if (lower.contains("reliab") || lower.contains("resilien") || lower.contains("fault")) return "reliability";
        if (lower.contains("maintain") || lower.contains("readab") || lower.contains("complex")) return "maintainability";
        return "maintainability";
    }

    private String normalizeLanguage(String language) {
        if (language == null) return "";
        String lower = language.toLowerCase().trim();
        if (lower.contains("java")) return "java";
        if (lower.contains("python")) return "python";
        if (lower.contains("javascript") || lower.contains("js")) return "javascript";
        if (lower.contains("typescript") || lower.contains("ts")) return "typescript";
        if (lower.equals("go") || lower.contains("golang")) return "go";
        if (lower.contains("rust")) return "rust";
        return "";
    }
}
