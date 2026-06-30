import { useParams, Link } from 'react-router-dom';
import { useReviewDetail } from '@/hooks/useReviews';
import { StatusBadge } from '@/components/StatusBadge';
import { Card, CardContent, CardHeader, CardTitle } from '@/components/ui/card';
import { Badge } from '@/components/ui/badge';
import { Button } from '@/components/ui/button';
import { formatDuration, formatTimestamp, timeAgo, formatNumber } from '@/utils/format';
import { ArrowLeft, Clock, GitCommit, Cpu, AlertCircle, CheckCircle2 } from 'lucide-react';
import type { ReviewDetail } from '@/types/dashboard';

export default function ReviewDetailPage() {
  const { id } = useParams<{ id: string }>();
  const { data, isLoading, error } = useReviewDetail(id!);

  if (isLoading) {
    return <div className="flex h-96 items-center justify-center"><div className="h-8 w-8 animate-spin rounded-full border-2 border-primary border-t-transparent" /></div>;
  }

  if (error || !data) {
    return (
      <div className="flex h-96 items-center justify-center">
        <div className="text-center">
          <AlertCircle className="mx-auto h-12 w-12 text-red-400" />
          <h2 className="mt-4 text-lg font-semibold">Review not found</h2>
          <Link to="/reviews"><Button variant="ghost">Back to reviews</Button></Link>
        </div>
      </div>
    );
  }

  return (
    <div className="space-y-6 animate-fade-in">
      <div className="flex items-center gap-4">
        <Link to="/reviews"><Button variant="ghost" size="icon"><ArrowLeft className="h-4 w-4" /></Button></Link>
        <div>
          <div className="flex items-center gap-3">
            <h1 className="text-2xl font-bold tracking-tight">{data.repository} #{data.prNumber}</h1>
            <StatusBadge status={data.status} />
          </div>
          <p className="text-sm text-muted-foreground mt-1">{data.prTitle || 'No title'}</p>
        </div>
      </div>

      <div className="grid gap-4 md:grid-cols-4">
        <Card><CardContent className="p-4">
          <div className="flex items-center gap-2 text-sm text-muted-foreground"><Clock className="h-4 w-4" /> Duration</div>
          <p className="mt-1 text-lg font-semibold">{formatDuration(data.durationSeconds)}</p>
        </CardContent></Card>
        <Card><CardContent className="p-4">
          <div className="flex items-center gap-2 text-sm text-muted-foreground"><GitCommit className="h-4 w-4" /> Head SHA</div>
          <p className="mt-1 text-sm font-mono">{data.headSha?.substring(0, 7) ?? '—'}</p>
        </CardContent></Card>
        <Card><CardContent className="p-4">
          <div className="flex items-center gap-2 text-sm text-muted-foreground"><Cpu className="h-4 w-4" /> Retries</div>
          <p className="mt-1 text-lg font-semibold">{data.retryCount}</p>
        </CardContent></Card>
        <Card><CardContent className="p-4">
          <div className="flex items-center gap-2 text-sm text-muted-foreground"><CheckCircle2 className="h-4 w-4" /> GitHub Review</div>
          <p className="mt-1 text-lg font-semibold">{data.githubReviewId != null ? `#${data.githubReviewId}` : '—'}</p>
        </CardContent></Card>
      </div>

      <div className="grid gap-4 md:grid-cols-2">
        <Card><CardHeader><CardTitle className="text-sm">Analysis Details</CardTitle></CardHeader>
          <CardContent className="space-y-3">
            <Row label="Model" value={data.latestAnalysis?.modelUsed ?? '—'} />
            <Row label="Tokens Used" value={data.latestAnalysis ? formatNumber(data.latestAnalysis.tokensUsed) : '—'} />
            <Row label="Analysis Time" value={data.latestAnalysis ? formatDuration(data.latestAnalysis.analysisTimeMs / 1000) : '—'} />
            <Row label="Similar Patterns" value={data.latestAnalysis ? String(data.latestAnalysis.similarPatternsFound) : '—'} />
            <Row label="Analyzed At" value={data.latestAnalysis ? formatTimestamp(data.latestAnalysis.analyzedAt) : '—'} />
          </CardContent>
        </Card>

        <Card><CardHeader><CardTitle className="text-sm">PR Details</CardTitle></CardHeader>
          <CardContent className="space-y-3">
            <Row label="Branch" value={data.branch ?? '—'} />
            <Row label="Base Branch" value={data.baseRef ?? '—'} />
            <Row label="Base SHA" value={data.baseSha?.substring(0, 7) ?? '—'} />
            <Row label="Created" value={formatTimestamp(data.createdAt)} />
            <Row label="Completed" value={formatTimestamp(data.completedAt)} />
          </CardContent>
        </Card>
      </div>

      {data.errorMessage && (
        <Card className="border-red-500/20">
          <CardHeader><CardTitle className="flex items-center gap-2 text-sm text-red-400"><AlertCircle className="h-4 w-4" /> Error</CardTitle></CardHeader>
          <CardContent><p className="text-sm text-muted-foreground">{data.errorMessage}</p></CardContent>
        </Card>
      )}

      {data.codeDiffPreview && (
        <Card><CardHeader><CardTitle className="text-sm">Code Diff Preview</CardTitle></CardHeader>
          <CardContent>
            <pre className="max-h-48 overflow-auto rounded bg-muted p-4 text-xs font-mono">{data.codeDiffPreview}</pre>
          </CardContent>
        </Card>
      )}

      {data.aiReviewContent && (
        <Card><CardHeader><CardTitle className="text-sm">AI Review Content</CardTitle></CardHeader>
          <CardContent>
            <div className="prose prose-invert max-w-none text-sm text-muted-foreground whitespace-pre-wrap">{data.aiReviewContent}</div>
          </CardContent>
        </Card>
      )}

      {data.githubReviewId && (
        <div className="flex justify-end">
          <Badge variant="secondary" className="text-xs">Published to GitHub as review #{data.githubReviewId}</Badge>
        </div>
      )}
    </div>
  );
}

function Row({ label, value }: { label: string; value: string }) {
  return (
    <div className="flex justify-between text-sm">
      <span className="text-muted-foreground">{label}</span>
      <span className="font-medium">{value}</span>
    </div>
  );
}
