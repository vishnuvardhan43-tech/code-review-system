package com.vishnu.code_review_assistant.github;

import java.util.Collections;
import java.util.List;

public class RepositoryContext {

    private final String fullName;
    private final String primaryLanguage;
    private final List<String> ignorePatterns;
    private final List<String> skipBranches;
    private final int maxDiffFileSize;

    public RepositoryContext(String fullName, String primaryLanguage,
                             List<String> ignorePatterns, List<String> skipBranches,
                             int maxDiffFileSize) {
        this.fullName = fullName;
        this.primaryLanguage = primaryLanguage;
        this.ignorePatterns = ignorePatterns != null ? ignorePatterns : Collections.emptyList();
        this.skipBranches = skipBranches != null ? skipBranches : Collections.emptyList();
        this.maxDiffFileSize = maxDiffFileSize;
    }

    public static RepositoryContext defaults(String fullName) {
        return new RepositoryContext(fullName, null,
                List.of("*.lock", "package-lock.json", "*.min.js", "*.min.css",
                        "vendor/**", "node_modules/**", "*.generated.*",
                        "*.pb.go", "*.pb.java", "dist/**", "build/**"),
                List.of("main", "master", "develop"),
                500000);
    }

    public String getFullName() { return fullName; }
    public String getPrimaryLanguage() { return primaryLanguage; }
    public List<String> getIgnorePatterns() { return ignorePatterns; }
    public List<String> getSkipBranches() { return skipBranches; }
    public int getMaxDiffFileSize() { return maxDiffFileSize; }
}
