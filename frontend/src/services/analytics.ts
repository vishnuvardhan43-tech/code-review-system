import { api } from './api';
import type { AnalyticsTrend, AnalyticsConfidence } from '@/types/analytics';

export function fetchAnalyticsTrends(params?: Record<string, string>): Promise<AnalyticsTrend> {
  return api.getPaginated<AnalyticsTrend>('/analytics/trends', params);
}

export function fetchConfidenceAnalytics(): Promise<AnalyticsConfidence> {
  return api.get<AnalyticsConfidence>('/analytics/confidence');
}
