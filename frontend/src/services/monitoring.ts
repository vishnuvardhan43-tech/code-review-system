import { api } from './api';
import type { MonitoringPipeline, MonitoringWebhook } from '@/types/monitoring';

export function fetchPipelineMonitoring(): Promise<MonitoringPipeline> {
  return api.get<MonitoringPipeline>('/monitoring/pipeline');
}

export function fetchWebhookMonitoring(): Promise<MonitoringWebhook> {
  return api.get<MonitoringWebhook>('/monitoring/webhooks');
}
