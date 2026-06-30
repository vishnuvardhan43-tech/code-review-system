import { useQuery } from '@tanstack/react-query';
import { fetchSystemHealth } from '@/services/system';
import { Card, CardContent, CardHeader, CardTitle } from '@/components/ui/card';
import { healthColor } from '@/utils/format';
import { Cpu, Database, Server, Github, Activity, Gauge } from 'lucide-react';
import type { SystemHealth } from '@/types/system';

export default function SystemHealthPage() {
  const { data, isLoading } = useQuery({
    queryKey: ['system', 'health'],
    queryFn: fetchSystemHealth,
    refetchInterval: 15_000,
  });

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-2xl font-bold tracking-tight">System Health</h1>
        <p className="text-sm text-muted-foreground mt-1">Backend services, rate limits, and async worker status</p>
      </div>

      <div className="grid gap-4 md:grid-cols-2 lg:grid-cols-3">
        <HealthCard title="Backend" status={data?.backend.status} details={data?.backend.details} icon={<Server className="h-5 w-5" />} />
        <HealthCard title="Ollama" status={data?.ollama.status} details={data?.ollama.details} icon={<Cpu className="h-5 w-5" />} />
        <HealthCard title="Qdrant" status={data?.qdrant.status} details={data?.qdrant.details} icon={<Database className="h-5 w-5" />} />
        <HealthCard title="GitHub API" status={data?.gitHubApi.status} details={data?.gitHubApi.details} icon={<Github className="h-5 w-5" />} />
      </div>

      <div className="grid gap-4 md:grid-cols-2">
        <Card>
          <CardHeader><CardTitle className="flex items-center gap-2 text-sm"><Gauge className="h-4 w-4" /> GitHub Rate Limit</CardTitle></CardHeader>
          <CardContent>
            <div className="flex items-baseline gap-3">
              <span className="text-3xl font-bold">{data?.gitHubRateLimit.remaining}</span>
              <span className="text-muted-foreground">/ {data?.gitHubRateLimit.limit}</span>
            </div>
            <div className="mt-3 h-2 rounded-full bg-secondary">
              <div
                className={`h-full rounded-full transition-all ${data?.gitHubRateLimit.isHealthy ? 'bg-green-400' : 'bg-red-400'}`}
                style={{ width: `${data ? (data.gitHubRateLimit.remaining / data.gitHubRateLimit.limit) * 100 : 0}%` }}
              />
            </div>
            <p className={`mt-2 text-xs ${data?.gitHubRateLimit.isHealthy ? 'text-green-400' : 'text-red-400'}`}>
              {data?.gitHubRateLimit.isHealthy ? 'Healthy' : 'Low — requests may be throttled'}
            </p>
          </CardContent>
        </Card>

        <Card>
          <CardHeader><CardTitle className="flex items-center gap-2 text-sm"><Activity className="h-4 w-4" /> Async Executor</CardTitle></CardHeader>
          <CardContent className="space-y-3">
            <div className="grid grid-cols-2 gap-3 text-sm">
              <Metric label="Active Threads" value={String(data?.asyncExecutor.activeThreads ?? '—')} />
              <Metric label="Pool Size" value={String(data?.asyncExecutor.poolSize ?? '—')} />
              <Metric label="Core Pool" value={String(data?.asyncExecutor.corePoolSize ?? '—')} />
              <Metric label="Max Pool" value={String(data?.asyncExecutor.maxPoolSize ?? '—')} />
              <Metric label="Queue Size" value={String(data?.asyncExecutor.queueSize ?? '—')} />
            </div>
          </CardContent>
        </Card>
      </div>
    </div>
  );
}

function HealthCard({ title, status, details, icon }: { title: string; status?: string; details?: string; icon: React.ReactNode }) {
  return (
    <Card>
      <CardContent className="p-5">
        <div className="flex items-center justify-between">
          <div className="flex items-center gap-3">
            <div className="text-muted-foreground">{icon}</div>
            <div>
              <p className="font-medium">{title}</p>
              <p className={`text-sm font-medium ${healthColor(status ?? 'UNKNOWN')}`}>
                {status ?? 'UNKNOWN'}
              </p>
            </div>
          </div>
          <div className={`h-3 w-3 rounded-full ${status === 'UP' || status === 'HEALTHY' ? 'bg-green-400' : status === 'DEGRADED' || status === 'LOW' ? 'bg-yellow-400' : 'bg-gray-400'}`} />
        </div>
        {details && <p className="mt-2 text-xs text-muted-foreground">{details}</p>}
      </CardContent>
    </Card>
  );
}

function Metric({ label, value }: { label: string; value: string }) {
  return (
    <div>
      <p className="text-xs text-muted-foreground">{label}</p>
      <p className="font-semibold">{value}</p>
    </div>
  );
}
