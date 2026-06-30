import { useState } from 'react';
import { Link } from 'react-router-dom';
import { useReviews } from '@/hooks/useReviews';
import { StatusBadge } from '@/components/StatusBadge';
import { Card, CardContent, CardHeader, CardTitle } from '@/components/ui/card';
import { Button } from '@/components/ui/button';
import { formatNumber, formatDuration, timeAgo } from '@/utils/format';
import type { PaginatedResponse } from '@/types/api';
import type { ReviewSummary } from '@/types/dashboard';
import { Search, ChevronLeft, ChevronRight, ExternalLink } from 'lucide-react';

export default function ReviewsPage() {
  const [page, setPage] = useState(0);
  const [statusFilter, setStatusFilter] = useState('');
  const { data, isLoading } = useReviews({ page: String(page), size: '20', ...(statusFilter ? { status: statusFilter } : {}) });

  return (
    <div className="space-y-6">
      <div className="flex items-center justify-between">
        <div>
          <h1 className="text-2xl font-bold tracking-tight">Review Explorer</h1>
          <p className="text-sm text-muted-foreground mt-1">Browse all AI code reviews</p>
        </div>
        <div className="flex gap-2">
          {['', 'COMPLETED', 'FAILED', 'PROCESSING'].map((s) => (
            <Button key={s} variant={statusFilter === s ? 'default' : 'outline'} size="sm" onClick={() => { setStatusFilter(s); setPage(0); }}>
              {s || 'All'}
            </Button>
          ))}
        </div>
      </div>

      <Card>
        <CardContent className="p-0">
          <div className="overflow-x-auto">
            <table className="w-full text-sm">
              <thead>
                <tr className="border-b text-left text-muted-foreground">
                  <th className="p-4 font-medium">Repository</th>
                  <th className="p-4 font-medium">PR</th>
                  <th className="p-4 font-medium">Title</th>
                  <th className="p-4 font-medium">Status</th>
                  <th className="p-4 font-medium">Duration</th>
                  <th className="p-4 font-medium">Tokens</th>
                  <th className="p-4 font-medium">Model</th>
                  <th className="p-4 font-medium">When</th>
                  <th className="p-4 font-medium" />
                </tr>
              </thead>
              <tbody>
                {isLoading ? (
                  <tr><td colSpan={9} className="p-8 text-center text-muted-foreground">Loading...</td></tr>
                ) : data?.content?.length === 0 ? (
                  <tr><td colSpan={9} className="p-8 text-center text-muted-foreground">No reviews found</td></tr>
                ) : (
                  data?.content?.map((r: ReviewSummary) => (
                    <tr key={r.id} className="border-b last:border-0 hover:bg-muted/50">
                      <td className="p-4 text-muted-foreground">{r.repository}</td>
                      <td className="p-4 font-mono text-xs">#{r.prNumber}</td>
                      <td className="p-4 max-w-[200px] truncate">{r.prTitle}</td>
                      <td className="p-4"><StatusBadge status={r.status} /></td>
                      <td className="p-4 text-muted-foreground">{formatDuration(r.durationSeconds)}</td>
                      <td className="p-4 font-mono text-xs text-muted-foreground">{formatNumber(r.tokensUsed)}</td>
                      <td className="p-4 font-mono text-xs text-muted-foreground">{r.modelUsed ?? '—'}</td>
                      <td className="p-4 text-muted-foreground">{timeAgo(r.createdAt)}</td>
                      <td className="p-4">
                        <Link to={`/reviews/${r.id}`}>
                          <Button variant="ghost" size="icon"><ExternalLink className="h-4 w-4" /></Button>
                        </Link>
                      </td>
                    </tr>
                  ))
                )}
              </tbody>
            </table>
          </div>
        </CardContent>
      </Card>

      {data && (
        <div className="flex items-center justify-between text-sm text-muted-foreground">
          <span>Page {page + 1} of {data.totalPages} ({data.totalElements} total)</span>
          <div className="flex gap-2">
            <Button variant="outline" size="sm" disabled={page <= 0} onClick={() => setPage(page - 1)}>
              <ChevronLeft className="h-4 w-4" /> Previous
            </Button>
            <Button variant="outline" size="sm" disabled={page >= data.totalPages - 1} onClick={() => setPage(page + 1)}>
              Next <ChevronRight className="h-4 w-4" />
            </Button>
          </div>
        </div>
      )}
    </div>
  );
}
