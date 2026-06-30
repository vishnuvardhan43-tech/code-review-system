import { useQuery } from '@tanstack/react-query';
import { fetchDashboardOverview } from '@/services/dashboard';

export function useDashboardOverview() {
  return useQuery({
    queryKey: ['dashboard', 'overview'],
    queryFn: fetchDashboardOverview,
    refetchInterval: 30_000,
  });
}
