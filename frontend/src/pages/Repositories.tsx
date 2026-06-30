import { useQuery } from '@tanstack/react-query';
import { api } from '@/services/api';
import type { RepositoryInsights } from '@/types/repository';
import { Card, CardContent, CardHeader, CardTitle } from '@/components/ui/card';
import { StatCard } from '@/features/dashboard/StatCard';
import { formatNumber } from '@/utils/format';
import { GitBranch, BarChart3, BookOpen } from 'lucide-react';

export default function RepositoriesPage() {
  const { data, isLoading } = useQuery({
    queryKey: ['repositories'],
    queryFn: () => api.get<RepositoryInsights>('/repositories'),
  });

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-2xl font-bold tracking-tight">Repository Insights</h1>
        <p className="text-sm text-muted-foreground mt-1">Activity and analytics across all repositories</p>
      </div>

      <div className="grid gap-4 md:grid-cols-3">
        <StatCard title="Total Repositories" value={data?.totalRepositories ?? 0} icon={<GitBranch className="h-4 w-4" />} />
        <StatCard title="Active Repos (30d)" value={data?.mostActive.length ?? 0} icon={<BarChart3 className="h-4 w-4" />} />
        <StatCard title="Languages" value={data?.languageDistribution.length ?? 0} icon={<BookOpen className="h-4 w-4" />} />
      </div>

      <Card>
        <CardHeader><CardTitle className="text-sm">Most Active Repositories</CardTitle></CardHeader>
        <CardContent>
          <div className="overflow-x-auto">
            <table className="w-full text-sm">
              <thead>
                <tr className="border-b text-left text-muted-foreground">
                  <th className="pb-3 font-medium">Repository</th>
                  <th className="pb-3 font-medium">Reviews</th>
                  <th className="pb-3 font-medium">Succeeded</th>
                  <th className="pb-3 font-medium">Failed</th>
                  <th className="pb-3 font-medium">Last Activity</th>
                </tr>
              </thead>
              <tbody>
                {data?.mostActive?.map((repo) => (
                  <tr key={repo.repository} className="border-b last:border-0 hover:bg-muted/50">
                    <td className="py-3 font-medium">{repo.repository}</td>
                    <td className="py-3">{formatNumber(repo.reviewCount)}</td>
                    <td className="py-3 text-green-400">{formatNumber(repo.successCount)}</td>
                    <td className="py-3 text-red-400">{formatNumber(repo.failureCount)}</td>
                    <td className="py-3 text-muted-foreground text-xs">{repo.lastActivity ? new Date(repo.lastActivity).toLocaleDateString() : '—'}</td>
                  </tr>
                ))}
                {(!data?.mostActive || data.mostActive.length === 0) && (
                  <tr><td colSpan={5} className="py-8 text-center text-muted-foreground">No repository activity yet</td></tr>
                )}
              </tbody>
            </table>
          </div>
        </CardContent>
      </Card>

      <div className="grid gap-4 md:grid-cols-2">
        <Card><CardHeader><CardTitle className="text-sm">Language Distribution</CardTitle></CardHeader>
          <CardContent className="text-center text-muted-foreground py-8">
            Language tracking requires review content parsing
          </CardContent>
        </Card>
        <Card><CardHeader><CardTitle className="text-sm">Top Issue Categories</CardTitle></CardHeader>
          <CardContent className="text-center text-muted-foreground py-8">
            Issue categorization requires Phase 3D metric persistence
          </CardContent>
        </Card>
      </div>
    </div>
  );
}
