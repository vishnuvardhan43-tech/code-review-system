import { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { Card, CardContent, CardHeader, CardTitle } from '@/components/ui/card';
import { Button } from '@/components/ui/button';
import { api } from '@/services/api';
import { CheckCircle2, XCircle, Loader2, GitPullRequest, ExternalLink } from 'lucide-react';

interface TriggerResponse {
  taskId: string;
  status: string;
  message: string;
  repository: string;
  prNumber: number;
}

export default function SettingsPage() {
  const [prUrl, setPrUrl] = useState('');
  const [loading, setLoading] = useState(false);
  const [result, setResult] = useState<TriggerResponse | null>(null);
  const [error, setError] = useState<string | null>(null);
  const navigate = useNavigate();

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setLoading(true);
    setResult(null);
    setError(null);

    try {
      const res = await api.post<TriggerResponse>('/reviews/trigger', { prUrl });
      setResult(res);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to trigger review');
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-2xl font-bold tracking-tight">Settings</h1>
        <p className="text-sm text-muted-foreground mt-1">Platform configuration and preferences</p>
      </div>

      <Card>
        <CardHeader>
          <CardTitle className="flex items-center gap-2 text-sm">
            <GitPullRequest className="h-4 w-4" /> Trigger Manual Review
          </CardTitle>
        </CardHeader>
        <CardContent>
          <form onSubmit={handleSubmit} className="space-y-4">
            <div>
              <label htmlFor="prUrl" className="text-sm font-medium mb-1.5 block text-muted-foreground">
                Pull Request URL
              </label>
              <input
                id="prUrl"
                type="url"
                value={prUrl}
                onChange={(e) => setPrUrl(e.target.value)}
                placeholder="https://github.com/owner/repo/pull/123"
                className="flex h-10 w-full rounded-md border border-input bg-transparent px-3 py-2 text-sm shadow-sm placeholder:text-muted-foreground focus-visible:outline-none focus-visible:ring-1 focus-visible:ring-ring disabled:cursor-not-allowed disabled:opacity-50"
                required
              />
              <p className="mt-1.5 text-xs text-muted-foreground">
                Enter a public GitHub pull request URL to trigger an AI code review
              </p>
            </div>

            <Button type="submit" disabled={loading || !prUrl.trim()}>
              {loading ? (
                <><Loader2 className="mr-2 h-4 w-4 animate-spin" /> Triggering...</>
              ) : (
                <><GitPullRequest className="mr-2 h-4 w-4" /> Trigger Review</>
              )}
            </Button>
          </form>

          {error && (
            <div className="mt-4 flex items-start gap-2 rounded-md border border-destructive/30 bg-destructive/10 p-3 text-sm">
              <XCircle className="mt-0.5 h-4 w-4 shrink-0 text-destructive" />
              <span className="text-destructive-foreground">{error}</span>
            </div>
          )}

          {result && (
            <div className="mt-4 space-y-3 rounded-md border border-green-500/30 bg-green-500/10 p-4">
              <div className="flex items-center gap-2 text-sm font-medium text-green-600">
                <CheckCircle2 className="h-4 w-4" /> Review triggered successfully
              </div>
              <div className="space-y-1 text-sm">
                <p className="text-muted-foreground">
                  Repository: <span className="font-medium text-foreground">{result.repository}</span>
                </p>
                <p className="text-muted-foreground">
                  PR Number: <span className="font-medium text-foreground">#{result.prNumber}</span>
                </p>
                <p className="text-muted-foreground">
                  Status: <span className="font-medium text-foreground capitalize">{result.status.toLowerCase()}</span>
                </p>
                <p className="text-muted-foreground">
                  Task ID: <span className="font-mono text-xs text-foreground">{result.taskId}</span>
                </p>
              </div>
              <Button
                variant="outline"
                size="sm"
                onClick={() => navigate('/reviews')}
              >
                <ExternalLink className="mr-2 h-3 w-3" /> View Reviews
              </Button>
            </div>
          )}
        </CardContent>
      </Card>

      <Card>
        <CardHeader>
          <CardTitle className="flex items-center gap-2 text-sm">
            <span className="text-muted-foreground">Coming Soon</span>
          </CardTitle>
        </CardHeader>
        <CardContent className="text-sm text-muted-foreground">
          <p>Future settings for configuring:</p>
          <ul className="mt-2 ml-4 list-disc space-y-1">
            <li>Repository-specific review strategies</li>
            <li>Model selection preferences</li>
            <li>Notification and alert thresholds</li>
            <li>API token management</li>
            <li>Review suppression rules</li>
          </ul>
        </CardContent>
      </Card>
    </div>
  );
}
