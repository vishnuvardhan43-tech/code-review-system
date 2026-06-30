package com.vishnu.code_review_assistant.dto.dashboard;

import java.util.List;
import java.util.Map;

public record RepositoryInsightsDTO(
        long totalRepositories,
        List<RepoActivity> mostActive,
        List<LanguageStat> languageDistribution,
        List<IssueCategoryStat> topIssueCategories,
        List<Map<String, Object>> securityTrends,
        List<Map<String, Object>> architectureTrends
) {
    public record RepoActivity(String repository, long reviewCount, long successCount, long failureCount, String lastActivity) {}
    public record LanguageStat(String language, long count, double percentage) {}
    public record IssueCategoryStat(String category, long count, double percentage) {}
}
