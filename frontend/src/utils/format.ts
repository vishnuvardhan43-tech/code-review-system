export function formatNumber(n: number): string {
  if (n >= 1_000_000) return (n / 1_000_000).toFixed(1) + 'M';
  if (n >= 1_000) return (n / 1_000).toFixed(1) + 'K';
  return n.toLocaleString();
}

export function formatDuration(seconds: number | null | undefined): string {
  if (seconds == null || seconds <= 0) return '—';
  if (seconds < 60) return `${seconds}s`;
  if (seconds < 3600) return `${Math.floor(seconds / 60)}m ${seconds % 60}s`;
  return `${Math.floor(seconds / 3600)}h ${Math.floor((seconds % 3600) / 60)}m`;
}

export function formatTimestamp(iso: string | null | undefined): string {
  if (!iso) return '—';
  const d = new Date(iso);
  return d.toLocaleDateString('en-US', {
    month: 'short', day: 'numeric', hour: '2-digit', minute: '2-digit',
  });
}

export function formatDate(iso: string | null | undefined): string {
  if (!iso) return '—';
  return new Date(iso).toLocaleDateString('en-US', {
    month: 'short', day: 'numeric', year: 'numeric',
  });
}

export function timeAgo(iso: string | null | undefined): string {
  if (!iso) return '—';
  const seconds = Math.floor((Date.now() - new Date(iso).getTime()) / 1000);
  if (seconds < 60) return `${seconds}s ago`;
  if (seconds < 3600) return `${Math.floor(seconds / 60)}m ago`;
  if (seconds < 86400) return `${Math.floor(seconds / 3600)}h ago`;
  return `${Math.floor(seconds / 86400)}d ago`;
}

export function statusColor(status: string): string {
  switch (status.toLowerCase()) {
    case 'completed': return 'text-green-400 bg-green-500/10';
    case 'failed': return 'text-red-400 bg-red-500/10';
    case 'processing': case 'ai_analyzing': case 'generating_review': case 'posting_to_github': return 'text-blue-400 bg-blue-500/10';
    case 'received': case 'pending': return 'text-yellow-400 bg-yellow-500/10';
    case 'retrying': return 'text-orange-400 bg-orange-500/10';
    case 'stale': case 'superseded': return 'text-gray-400 bg-gray-500/10';
    default: return 'text-gray-400 bg-gray-500/10';
  }
}

export function healthColor(status: string): string {
  switch (status.toUpperCase()) {
    case 'UP': case 'HEALTHY': return 'text-green-400';
    case 'DEGRADED': return 'text-yellow-400';
    case 'DOWN': case 'UNHEALTHY': case 'LOW': return 'text-red-400';
    default: return 'text-gray-400';
  }
}
