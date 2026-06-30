import { useDashboardOverview } from '@/hooks/useDashboard';
import { StatCard } from '@/features/dashboard/StatCard';
import { StatusBadge } from '@/components/StatusBadge';
import { Card, CardContent, CardHeader, CardTitle } from '@/components/ui/card';
import { formatNumber, formatDuration, timeAgo, healthColor } from '@/utils/format';
import {
  Activity, CheckCircle2, XCircle, Clock, GitBranch, Brain, BarChart3, Zap, Shield,
} from 'lucide-react';

export default function OverviewPage() {
  const { data, isLoading, error } = useDashboardOverview();

  if (isLoading) return <PageSkeleton />;
  if (error) return <ErrorState message={(error as Error).message} />;

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-2xl font-bold tracking-tight">Dashboard</h1>
        <p className="text-sm text-muted-foreground mt-1">
          AI Code Review Platform Overview · {data?.activeRepositories} active repositories
        </p>
      </div>

      <div className="grid gap-4 md:grid-cols-2 lg:grid-cols-4">
        <StatCard title="Total Reviews" value={formatNumber(data?.totalReviews ?? 0)} icon={<FileTextIcon />} />
        <StatCard title="Completed" value={formatNumber(data?.completedReviews ?? 0)} subtitle={`${data?.successRate.toFixed(1)}% success rate`} icon={<CheckCircle2 className="h-4 w-4 text-green-400" />} />
        <StatCard title="Failed" value={formatNumber(data?.failedReviews ?? 0)} subtitle={`${data?.retryRate}% retry rate`} icon={<XCircle className="h-4 w-4 text-red-400" />} />
        <StatCard title="Avg Latency" value={formatDuration(data?.averageLatencySeconds ?? 0)} icon={<Clock className="h-4 w-4" />} />
        <StatCard title="In Progress" value={formatNumber(data?.inProgressReviews ?? 0)} subtitle="active analyses" icon={<Activity className="h-4 w-4 text-blue-400" />} />
        <StatCard title="Pending" value={formatNumber(data?.pendingReviews ?? 0)} subtitle="awaiting processing" icon={<Clock className="h-4 w-4 text-yellow-400" />} />
        <StatCard title="Webhooks" value={formatNumber(data?.totalWebhooksReceived ?? 0)} subtitle="total events received" icon={<Zap className="h-4 w-4" />} />
        <StatCard title="Tokens Used" value={formatNumber(data?.totalTokensUsed ?? 0)} icon={<Brain className="h-4 w-4 text-purple-400" />} />
      </div>

      <div className="grid gap-4 md:grid-cols-2">
        <Card>
          <CardHeader>
            <CardTitle className="flex items-center gap-2 text-sm">
              <Shield className="h-4 w-4" /> AI Reliability Score
            </CardTitle>
          </CardHeader>
          <CardContent>
            <div className="flex items-baseline gap-2">
              <span className="text-5xl font-bold">{data?.aiReliabilityScore.toFixed(0)}</span>
              <span className="text-lg text-muted-foreground">/100</span>
            </div>
            <div className="mt-4 h-2 rounded-full bg-secondary">
              <div
                className="h-full rounded-full bg-primary transition-all"
                style={{ width: `${data?.aiReliabilityScore ?? 0}%` }}
              />
            </div>
            <p className="mt-2 text-xs text-muted-foreground">Based on success rate, latency, and pipeline health</p>
          </CardContent>
        </Card>

        <Card>
          <CardHeader>
            <CardTitle className="flex items-center gap-2 text-sm">
              <BarChart3 className="h-4 w-4" /> Pipeline Summary
            </CardTitle>
          </CardHeader>
          <CardContent className="space-y-3">
            <MetricBar label="Success Rate" value={`${data?.successRate.toFixed(1)}%`} pct={data?.successRate ?? 0} />
            <MetricBar label="Latency" value={formatDuration(data?.averageLatencySeconds ?? 0)} pct={Math.min(100, ((data?.averageLatencySeconds ?? 0) / 120) * 100)} />
            <MetricBar label="Retry Rate" value={`${data?.retryRate}%`} pct={data?.retryRate ?? 0} />
          </CardContent>
        </Card>
      </div>

      <Card>
        <CardHeader>
          <CardTitle className="text-sm">Recent Reviews</CardTitle>
        </CardHeader>
        <CardContent>
          <div className="overflow-x-auto">
            <table className="w-full text-sm">
              <thead>
                <tr className="border-b text-left text-muted-foreground">
                  <th className="pb-3 font-medium">Repository</th>
                  <th className="pb-3 font-medium">PR</th>
                  <th className="pb-3 font-medium">Title</th>
                  <th className="pb-3 font-medium">Status</th>
                  <th className="pb-3 font-medium">Duration</th>
                  <th className="pb-3 font-medium">Model</th>
                  <th className="pb-3 font-medium">When</th>
                </tr>
              </thead>
              <tbody>
                {data?.recentReviews?.map((r) => (
                  <tr key={r.id} className="border-b last:border-0 hover:bg-muted/50">
                    <td className="py-3 text-muted-foreground">{r.repository}</td>
                    <td className="py-3 font-mono text-xs">#{r.prNumber}</td>
                    <td className="py-3 max-w-[200px] truncate">{r.prTitle}</td>
                    <td className="py-3"><StatusBadge status={r.status} /></td>
                    <td className="py-3 text-muted-foreground">{formatDuration(r.durationSeconds)}</td>
                    <td className="py-3 font-mono text-xs text-muted-foreground">{r.modelUsed ?? '—'}</td>
                    <td className="py-3 text-muted-foreground">{timeAgo(r.createdAt)}</td>
                  </tr>
                ))}
                {(!data?.recentReviews || data.recentReviews.length === 0) && (
                  <tr><td colSpan={7} className="py-8 text-center text-muted-foreground">No recent reviews</td></tr>
                )}
              </tbody>
            </table>
          </div>
        </CardContent>
      </Card>
    </div>
  );
}

function MetricBar({ label, value, pct }: { label: string; value: string; pct: number }) {
  return (
    <div>
      <div className="flex justify-between text-sm mb-1">
        <span className="text-muted-foreground">{label}</span>
        <span className="font-medium">{value}</span>
      </div>
      <div className="h-1.5 rounded-full bg-secondary">
        <div className="h-full rounded-full bg-primary/60" style={{ width: `${pct}%` }} />
      </div>
    </div>
  );
}

function FileTextIcon() {
  return (
    <svg className="h-4 w-4" fill="none" viewBox="0 0 24 24" stroke="currentColor" strokeWidth={2}>
      <path strokeLinecap="round" strokeLinejoin="round" d="M9 12h6m-6 4h6m2 5H7a2 2 0 01-2-2V5a2 2 0 012-2h5.586a1 1 0 01.707.293l5.414 5.414a1 1 0 01.293.707V19a2 2 0 01-2 2z" />
    </svg>
  );
}

function PageSkeleton() {
  return (
    <div className="space-y-6 animate-pulse">
      <div className="h-8 w-48 rounded bg-muted" />
      <div className="grid gap-4 md:grid-cols-4">
        {[...Array(8)].map((_, i) => <div key={i} className="h-24 rounded-lg bg-muted" />)}
      </div>
    </div>
  );
}

function ErrorState({ message }: { message: string }) {
  return (
    <div className="flex h-96 items-center justify-center">
      <div className="text-center">
        <XCircle className="mx-auto h-12 w-12 text-red-400" />
        <h2 className="mt-4 text-lg font-semibold">Failed to load dashboard</h2>
        <p className="mt-2 text-sm text-muted-foreground">{message}</p>
      </div>
    </div>
  );
}
