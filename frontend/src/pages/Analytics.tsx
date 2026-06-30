import { useAnalyticsTrends, useConfidenceAnalytics } from '@/hooks/useAnalytics';
import { Card, CardContent, CardHeader, CardTitle } from '@/components/ui/card';
import { StatCard } from '@/features/dashboard/StatCard';
import {
  LineChart, Line, BarChart, Bar, XAxis, YAxis, CartesianGrid, Tooltip, ResponsiveContainer, PieChart, Pie, Cell,
} from 'recharts';
import { Brain, ShieldAlert, BarChart3, TrendingUp } from 'lucide-react';

export default function AnalyticsPage() {
  const { data: trends, isLoading: trendsLoading } = useAnalyticsTrends({ interval: 'day' });
  const { data: confidence, isLoading: confLoading } = useConfidenceAnalytics();

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-2xl font-bold tracking-tight">AI Analytics</h1>
        <p className="text-sm text-muted-foreground mt-1">Model intelligence, confidence, and review quality metrics</p>
      </div>

      <div className="grid gap-4 md:grid-cols-4">
        <StatCard title="Avg Confidence" value={confidence ? `${(confidence.averageConfidence * 100).toFixed(0)}%` : '—'} icon={<Brain className="h-4 w-4" />} />
        <StatCard title="Total Issues" value={confidence?.totalIssues ?? 0} icon={<BarChart3 className="h-4 w-4" />} />
        <StatCard title="Suppressed" value={confidence?.totalSuppressed ?? 0} subtitle={`${(confidence?.suppressionRate ?? 0 * 100).toFixed(1)}% rate`} icon={<ShieldAlert className="h-4 w-4 text-yellow-400" />} />
        <StatCard title="Hallucination Risk" value={confidence ? `${(confidence.averageHallucinationRisk * 100).toFixed(0)}%` : '—'} icon={<Brain className="h-4 w-4 text-red-400" />} />
      </div>

      {confidence?.note && (
        <Card className="border-yellow-500/20 bg-yellow-500/5">
          <CardContent className="p-4 text-sm text-muted-foreground">
            {confidence.note}
          </CardContent>
        </Card>
      )}

      <div className="grid gap-4 md:grid-cols-2">
        <Card>
          <CardHeader><CardTitle className="text-sm">Review Volume Trend</CardTitle></CardHeader>
          <CardContent>
            <ResponsiveContainer width="100%" height={250}>
              <LineChart data={trends?.reviewVolume ?? []}>
                <CartesianGrid strokeDasharray="3 3" stroke="hsl(var(--border))" />
                <XAxis dataKey="period" tick={{ fontSize: 11 }} stroke="hsl(var(--muted-foreground))" />
                <YAxis tick={{ fontSize: 11 }} stroke="hsl(var(--muted-foreground))" />
                <Tooltip contentStyle={{ background: 'hsl(var(--card))', border: '1px solid hsl(var(--border))', borderRadius: '8px' }} />
                <Line type="monotone" dataKey="value" stroke="hsl(var(--primary))" strokeWidth={2} dot={false} />
              </LineChart>
            </ResponsiveContainer>
          </CardContent>
        </Card>

        <Card>
          <CardHeader><CardTitle className="text-sm">Latency Trend</CardTitle></CardHeader>
          <CardContent>
            <ResponsiveContainer width="100%" height={250}>
              <BarChart data={trends?.latencyTrend ?? []}>
                <CartesianGrid strokeDasharray="3 3" stroke="hsl(var(--border))" />
                <XAxis dataKey="period" tick={{ fontSize: 11 }} stroke="hsl(var(--muted-foreground))" />
                <YAxis tick={{ fontSize: 11 }} stroke="hsl(var(--muted-foreground))" />
                <Tooltip contentStyle={{ background: 'hsl(var(--card))', border: '1px solid hsl(var(--border))' }} />
                <Bar dataKey="value" fill="hsl(var(--primary))" radius={[4, 4, 0, 0]} />
              </BarChart>
            </ResponsiveContainer>
          </CardContent>
        </Card>

        <Card>
          <CardHeader><CardTitle className="text-sm">Token Usage</CardTitle></CardHeader>
          <CardContent>
            <ResponsiveContainer width="100%" height={250}>
              <LineChart data={trends?.tokenUsageTrend ?? []}>
                <CartesianGrid strokeDasharray="3 3" stroke="hsl(var(--border))" />
                <XAxis dataKey="period" tick={{ fontSize: 11 }} stroke="hsl(var(--muted-foreground))" />
                <YAxis tick={{ fontSize: 11 }} stroke="hsl(var(--muted-foreground))" />
                <Tooltip contentStyle={{ background: 'hsl(var(--card))', border: '1px solid hsl(var(--border))' }} />
                <Line type="monotone" dataKey="value" stroke="#a78bfa" strokeWidth={2} dot={false} />
              </LineChart>
            </ResponsiveContainer>
          </CardContent>
        </Card>

        <Card>
          <CardHeader><CardTitle className="text-sm">Severity Distribution</CardTitle></CardHeader>
          <CardContent>
            <ResponsiveContainer width="100%" height={250}>
              <PieChart>
                <Pie data={confidence?.severityDistribution ?? []} dataKey="value" nameKey="name" cx="50%" cy="50%" outerRadius={80}>
                  {(confidence?.severityDistribution ?? []).map((entry, i) => (
                    <Cell key={i} fill={['#ef4444', '#f97316', '#eab308', '#6b7280'][i] ?? '#6b7280'} />
                  ))}
                </Pie>
                <Tooltip contentStyle={{ background: 'hsl(var(--card))', border: '1px solid hsl(var(--border))' }} />
              </PieChart>
            </ResponsiveContainer>
          </CardContent>
        </Card>
      </div>

      <Card>
        <CardHeader><CardTitle className="text-sm">AI Intelligence Pipeline</CardTitle></CardHeader>
        <CardContent>
          <div className="grid gap-4 md:grid-cols-3">
            <MetricTile label="Chunking Efficiency" value="—" desc="Requires metric persistence" />
            <MetricTile label="Compression Savings" value="—" desc="Requires metric persistence" />
            <MetricTile label="Retrieval Relevance" value="—" desc="Requires metric persistence" />
            <MetricTile label="Grounding Quality" value="—" desc="Requires metric persistence" />
            <MetricTile label="Hallucination Rate" value="—" desc="Requires metric persistence" />
            <MetricTile label="Model Latency" value="—" desc="Requires metric persistence" />
          </div>
        </CardContent>
      </Card>
    </div>
  );
}

function MetricTile({ label, value, desc }: { label: string; value: string; desc: string }) {
  return (
    <div className="rounded-lg border bg-card p-4">
      <p className="text-xs text-muted-foreground">{label}</p>
      <p className="mt-1 text-xl font-semibold">{value}</p>
      <p className="mt-1 text-xs text-muted-foreground">{desc}</p>
    </div>
  );
}
