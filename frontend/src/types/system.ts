export interface SystemHealth {
  backend: ComponentHealth;
  ollama: ComponentHealth;
  qdrant: ComponentHealth;
  gitHubApi: ComponentHealth;
  gitHubRateLimit: RateLimitHealth;
  asyncExecutor: AsyncHealth;
}

export interface ComponentHealth {
  name: string;
  status: string;
  lastChecked: number;
  details: string;
}

export interface RateLimitHealth {
  status: string;
  remaining: number;
  limit: number;
  resetEpoch: number;
  isHealthy: boolean;
}

export interface AsyncHealth {
  status: string;
  activeThreads: number;
  poolSize: number;
  queueSize: number;
  corePoolSize: number;
  maxPoolSize: number;
}
