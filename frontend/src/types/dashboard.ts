export interface DashboardOverview {
  totalReviews: number;
  activeRepositories: number;
  completedReviews: number;
  failedReviews: number;
  pendingReviews: number;
  inProgressReviews: number;
  totalWebhooksReceived: number;
  totalTokensUsed: number;
  averageLatencySeconds: number;
  aiReliabilityScore: number;
  successRate: number;
  retryRate: number;
  recentReviews: RecentReview[];
  generatedAt: string;
}

export interface RecentReview {
  id: string;
  repository: string;
  prNumber: number;
  status: string;
  prTitle: string;
  createdAt: string;
  completedAt: string | null;
  durationSeconds: number | null;
  modelUsed: string | null;
}

export interface ReviewSummary {
  id: string;
  repository: string;
  prNumber: number;
  prTitle: string;
  branch: string;
  status: string;
  errorMessage: string | null;
  retryCount: number;
  analysisTimeMs: number;
  tokensUsed: number;
  modelUsed: string | null;
  similarPatternsFound: number;
  createdAt: string;
  completedAt: string | null;
  durationSeconds: number | null;
}

export interface ReviewDetail {
  id: string;
  repository: string;
  prNumber: number;
  prTitle: string;
  branch: string;
  headSha: string;
  baseSha: string;
  baseRef: string;
  status: string;
  retryCount: number;
  errorMessage: string | null;
  codeDiffPreview: string | null;
  aiReviewContent: string | null;
  githubReviewId: number | null;
  createdAt: string;
  completedAt: string | null;
  durationSeconds: number | null;
  latestAnalysis: ReviewHistoryInfo | null;
}

export interface ReviewHistoryInfo {
  modelUsed: string;
  tokensUsed: number;
  analysisTimeMs: number;
  similarPatternsFound: number;
  analyzedAt: string;
}
