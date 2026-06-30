import { cn } from '@/utils/cn';
import { Badge } from '@/components/ui/badge';
import { statusColor } from '@/utils/format';

interface StatusBadgeProps {
  status: string;
  className?: string;
}

export function StatusBadge({ status, className }: StatusBadgeProps) {
  return (
    <Badge variant="outline" className={cn(statusColor(status), 'border-0', className)}>
      {status.replace(/_/g, ' ').toLowerCase()}
    </Badge>
  );
}
