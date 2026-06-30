import { useQuery } from '@tanstack/react-query';
import { fetchPipelineMonitoring, fetchWebhookMonitoring } from '@/services/monitoring';
import { Card, CardContent, CardHeader, CardTitle } from '@/components/ui/card';
import { StatCard } from '@/features/dashboard/StatCard';
import { StatusBadge } from '@/components/StatusBadge';
import { formatNumber } from '@/utils/format';
import {
  BarChart, Bar, XAxis, YAxis, CartesianGrid, Tooltip, ResponsiveContainer, Cell,
} from 'recharts';
import {
  Activity, CheckCircle2, XCircle, RefreshCw, Webhook, AlertTriangle, Clock,
} from 'lucide-react';

const STATUS_COLORS: Record<string, string> = {
  COMPLETED: '#22c55e', FAILED: '#ef4444', PROCESSING: '#3b82f6',
  AI_ANALYZING: '#3b82f6', GENERATING_REVIEW: '#8b5cf6', POSTING_TO_GITHUB: '#f59e0b',
  RECEIVED: '#eab308', RETRYING: '#f97316', STALE: '#6b7280', SUPERSEDED: '#6b7280',
};

export default function MonitoringPage() {
  const { data: pipeline, isLoading: pipeLoading } = useQuery({
    queryKey: ['monitoring', 'pipeline'],
    queryFn: fetchPipelineMonitoring,
    refetchInterval: 15_000,
  });
  const { data: webhooks, isLoading: webLoading } = useQuery({
    queryKey: ['monitoring', 'webhooks'],
    queryFn: fetchWebhookMonitoring,
    refetchInterval: 15_000,
  });

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-2xl font-bold tracking-tight">Pipeline Monitoring</h1>
        <p className="text-sm text-muted-foreground mt-1">Real-time pipeline health, task status, and webhook activity</p>
      </div>

      <div className="grid gap-4 md:grid-cols-4">
        <StatCard title="Total Tasks" value={formatNumber(pipeline?.totalTasks ?? 0)} icon={<Activity className="h-4 w-4" />} />
        <StatCard title="Completed" value={formatNumber(pipeline?.completedTasks ?? 0)} icon={<CheckCircle2 className="h-4 w-4 text-green-400" />} />
        <StatCard title="Failed" value={formatNumber(pipeline?.failedTasks ?? 0)} icon={<XCircle className="h-4 w-4 text-red-400" />} />
        <StatCard title="In Progress" value={formatNumber(pipeline?.inProgressTasks ?? 0)} icon={<RefreshCw className="h-4 w-4 text-blue-400" />} />
      </div>

      <div className="grid gap-4 md:grid-cols-2">
        <Card>
          <CardHeader><CardTitle className="text-sm">Pipeline Health</CardTitle></CardHeader>
          <CardContent className="space-y-4">
            <div className="flex items-center gap-3">
              <div className={`h-3 w-3 rounded-full ${pipeline?.health.overall === 'HEALTHY' ? 'bg-green-400' : pipeline?.health.overall === 'DEGRADED' ? 'bg-yellow-400' : 'bg-red-400'}`} />
              <span className="font-semibold">{pipeline?.health.overall ?? '—'}</span>
            </div>
            <div className="grid grid-cols-2 gap-4 text-sm">
              <Metric label="Completion Rate" value={`${pipeline?.health.completionRate.toFixed(1) ?? '—'}%`} />
              <Metric label="Failure Rate" value={`${pipeline?.health.failureRate.toFixed(1) ?? '—'}%`} />
              <Metric label="Retry Rate" value={`${pipeline?.health.retryRate.toFixed(1) ?? '—'}%`} />
              <Metric label="Total Retries" value={formatNumber(pipeline?.health.totalRetries ?? 0)} />
            </div>
          </CardContent>
        </Card>

        <Card>
          <CardHeader><CardTitle className="text-sm">Status Distribution</CardTitle></CardHeader>
          <CardContent>
            <ResponsiveContainer width="100%" height={200}>
              <BarChart data={Object.entries(pipeline?.statusDistribution ?? {}).map(([name, value]) => ({ name, value }))}>
                <CartesianGrid strokeDasharray="3 3" stroke="hsl(var(--border))" />
                <XAxis dataKey="name" tick={{ fontSize: 10 }} stroke="hsl(var(--muted-foreground))" />
                <YAxis tick={{ fontSize: 11 }} stroke="hsl(var(--muted-foreground))" />
                <Tooltip contentStyle={{ background: 'hsl(var(--card))', border: '1px solid hsl(var(--border))' }} />
                <Bar dataKey="value" radius={[4, 4, 0, 0]}>
                  {Object.entries(pipeline?.statusDistribution ?? {}).map(([name]) => (
                    <Cell key={name} fill={STATUS_COLORS[name] ?? '#6b7280'} />
                  ))}
                </Bar>
              </BarChart>
            </ResponsiveContainer>
          </CardContent>
        </Card>
      </div>

      <Card>
        <CardHeader><CardTitle className="flex items-center gap-2 text-sm"><Webhook className="h-4 w-4" /> Webhook Activity</CardTitle></CardHeader>
        <CardContent>
          <div className="grid gap-4 md:grid-cols-4">
            <Metric label="Total Events" value={formatNumber(webhooks?.totalEvents ?? 0)} />
            <Metric label="Completed" value={formatNumber(webhooks?.completedEvents ?? 0)} />
            <Metric label="Failed" value={formatNumber(webhooks?.failedEvents ?? 0)} />
            <Metric label="Processing" value={formatNumber(webhooks?.processingEvents ?? 0)} />
          </div>
          <div className="mt-4 flex items-center gap-2 text-sm">
            <span className="text-muted-foreground">Webhook Health:</span>
            <StatusBadge status={webhooks?.health.status ?? 'UNKNOWN'} />
            <span className="text-muted-foreground ml-4">
              Success rate: {(webhooks?.health.successRate ?? 0).toFixed(1)}% · 
              Last event: {webhooks?.health.lastEventMinutesAgo != null && webhooks.health.lastEventMinutesAgo >= 0 ? `${webhooks.health.lastEventMinutesAgo}m ago` : 'never'}
            </span>
          </div>
        </CardContent>
      </Card>
    </div>
  );
}

function Metric({ label, value }: { label: string; value: string }) {
  return (
    <div>
      <p className="text-xs text-muted-foreground">{label}</p>
      <p className="text-lg font-semibold">{value}</p>
    </div>
  );
}
