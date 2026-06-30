export interface AnalyticsTrend {
  reviewVolume: TimeSeriesPoint[];
  latencyTrend: TimeSeriesPoint[];
  tokenUsageTrend: TimeSeriesPoint[];
  successRateTrend: TimeSeriesPoint[];
  interval: string;
}

export interface TimeSeriesPoint {
  period: string;
  value: number;
}

export interface AnalyticsConfidence {
  averageConfidence: number;
  averageHallucinationRisk: number;
  totalSuppressed: number;
  totalDowngraded: number;
  totalIssues: number;
  suppressionRate: number;
  confidenceDistribution: Record<string, number>[];
  severityDistribution: Record<string, number>[];
  categoryDistribution: Record<string, number>[];
  hallucinationTypes: Record<string, number>[];
  note: string;
}
