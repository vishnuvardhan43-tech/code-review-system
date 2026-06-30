import { api } from './api';
import type { DashboardOverview } from '@/types/dashboard';

export function fetchDashboardOverview(): Promise<DashboardOverview> {
  return api.get<DashboardOverview>('/overview');
}
