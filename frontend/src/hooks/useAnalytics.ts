import { useQuery } from '@tanstack/react-query';
import { fetchAnalyticsTrends, fetchConfidenceAnalytics } from '@/services/analytics';

export function useAnalyticsTrends(params?: Record<string, string>) {
  return useQuery({
    queryKey: ['analytics', 'trends', params],
    queryFn: () => fetchAnalyticsTrends(params),
  });
}

export function useConfidenceAnalytics() {
  return useQuery({
    queryKey: ['analytics', 'confidence'],
    queryFn: fetchConfidenceAnalytics,
  });
}
