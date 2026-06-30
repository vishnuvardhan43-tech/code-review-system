import { api } from './api';
import type { SystemHealth } from '@/types/system';

export function fetchSystemHealth(): Promise<SystemHealth> {
  return api.get<SystemHealth>('/system/health');
}
