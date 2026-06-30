export interface RepositoryInsights {
  totalRepositories: number;
  mostActive: RepoActivity[];
  languageDistribution: LanguageStat[];
  topIssueCategories: IssueCategoryStat[];
  securityTrends: Record<string, unknown>[];
  architectureTrends: Record<string, unknown>[];
}

export interface RepoActivity {
  repository: string;
  reviewCount: number;
  successCount: number;
  failureCount: number;
  lastActivity: string;
}

export interface LanguageStat {
  language: string;
  count: number;
  percentage: number;
}

export interface IssueCategoryStat {
  category: string;
  count: number;
  percentage: number;
}
