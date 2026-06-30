export interface MonitoringPipeline {
  totalTasks: number;
  completedTasks: number;
  failedTasks: number;
  inProgressTasks: number;
  pendingTasks: number;
  staleTasks: number;
  retriedTasks: number;
  avgRetryCount: number;
  statusDistribution: Record<string, number>;
  health: PipelineHealth;
}

export interface PipelineHealth {
  overall: string;
  completionRate: number;
  failureRate: number;
  retryRate: number;
  totalRetries: number;
}

export interface MonitoringWebhook {
  totalEvents: number;
  completedEvents: number;
  failedEvents: number;
  ignoredEvents: number;
  processingEvents: number;
  byEventType: EventTypeCount[];
  byAction: EventTypeCount[];
  health: WebhookHealth;
}

export interface EventTypeCount {
  type: string;
  count: number;
}

export interface WebhookHealth {
  status: string;
  successRate: number;
  lastEventMinutesAgo: number;
}
