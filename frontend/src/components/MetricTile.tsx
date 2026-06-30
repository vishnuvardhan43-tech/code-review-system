import { cn } from '@/utils/cn';

interface MetricTileProps {
  label: string;
  value: string | number;
  icon?: React.ReactNode;
  className?: string;
}

export function MetricTile({ label, value, icon, className }: MetricTileProps) {
  return (
    <div className={cn('flex items-center gap-3 rounded-lg border bg-card p-4', className)}>
      {icon && <div className="text-muted-foreground">{icon}</div>}
      <div>
        <p className="text-xs text-muted-foreground">{label}</p>
        <p className="text-lg font-semibold">{value}</p>
      </div>
    </div>
  );
}
