package com.vishnu.code_review_assistant.github;

import com.vishnu.code_review_assistant.dto.CodeChangeDTO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.util.AntPathMatcher;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

@Slf4j
@Component
public class RepositoryContextService {

    private static final Map<String, String> EXTENSION_LANGUAGE_MAP = Map.ofEntries(
            Map.entry("java", "Java"),
            Map.entry("py", "Python"),
            Map.entry("js", "JavaScript"),
            Map.entry("ts", "TypeScript"),
            Map.entry("tsx", "TypeScript"),
            Map.entry("jsx", "JavaScript"),
            Map.entry("go", "Go"),
            Map.entry("rs", "Rust"),
            Map.entry("rb", "Ruby"),
            Map.entry("php", "PHP"),
            Map.entry("cs", "C#"),
            Map.entry("cpp", "C++"),
            Map.entry("c", "C"),
            Map.entry("h", "C"),
            Map.entry("hpp", "C++"),
            Map.entry("swift", "Swift"),
            Map.entry("kt", "Kotlin"),
            Map.entry("scala", "Scala"),
            Map.entry("sql", "SQL"),
            Map.entry("sh", "Shell"),
            Map.entry("yaml", "YAML"),
            Map.entry("yml", "YAML"),
            Map.entry("json", "JSON"),
            Map.entry("xml", "XML"),
            Map.entry("md", "Markdown"),
            Map.entry("html", "HTML"),
            Map.entry("css", "CSS"),
            Map.entry("vue", "Vue"),
            Map.entry("gradle", "Groovy"),
            Map.entry("toml", "TOML"),
            Map.entry("dockerfile", "Dockerfile"),
            Map.entry("tf", "HCL")
    );

    private final ConcurrentHashMap<String, RepositoryContext> contextCache = new ConcurrentHashMap<>();
    private final AntPathMatcher pathMatcher = new AntPathMatcher();

    public RepositoryContext getContext(String fullName) {
        return contextCache.computeIfAbsent(fullName, RepositoryContext::defaults);
    }

    public void registerContext(String fullName, RepositoryContext context) {
        contextCache.put(fullName, context);
        log.info("Repository context registered: {} - Language: {}, IgnorePatterns: {}, SkipBranches: {}",
                fullName, context.getPrimaryLanguage(),
                context.getIgnorePatterns().size(), context.getSkipBranches().size());
    }

    public boolean shouldSkipFile(String fullName, String filePath) {
        if (filePath == null) return true;

        RepositoryContext context = getContext(fullName);
        for (String pattern : context.getIgnorePatterns()) {
            if (pathMatcher.match(pattern, filePath)) {
                log.debug("File skipped by ignore pattern '{}': {}", pattern, filePath);
                return true;
            }
        }
        return false;
    }

    public boolean shouldSkipBranch(String fullName, String branch) {
        if (branch == null) return false;

        RepositoryContext context = getContext(fullName);
        boolean skip = context.getSkipBranches().contains(branch);
        if (skip) {
            log.info("Branch '{}' skipped for repository {}", branch, fullName);
        }
        return skip;
    }

    public String detectLanguage(String filePath) {
        if (filePath == null) return null;

        String fileName = filePath.substring(filePath.lastIndexOf('/') + 1);
        int dotIndex = fileName.lastIndexOf('.');
        if (dotIndex < 0) return null;

        String extension = fileName.substring(dotIndex + 1).toLowerCase();
        return EXTENSION_LANGUAGE_MAP.get(extension);
    }

    public List<CodeChangeDTO> filterIgnoredFiles(String fullName, List<CodeChangeDTO> changes) {
        if (changes == null || changes.isEmpty()) {
            return Collections.emptyList();
        }

        return changes.stream()
                .filter(change -> !shouldSkipFile(fullName, change.getFilePath()))
                .toList();
    }

    public boolean isOversizedChange(CodeChangeDTO change, String fullName) {
        if (change.getDiffContent() == null) return false;
        RepositoryContext context = getContext(fullName);
        return change.getDiffContent().length() > context.getMaxDiffFileSize();
    }
}
