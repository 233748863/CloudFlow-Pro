import * as React from 'react';
import { cn } from '@/lib/utils';

export type ProgressTone = 'default' | 'success' | 'warning' | 'danger' | 'info';

export interface ProgressProps extends React.HTMLAttributes<HTMLDivElement> {
  value: number;
  max?: number;
  tone?: ProgressTone;
  size?: 'xs' | 'sm' | 'md';
  showLabel?: boolean;
  label?: string;
}

const BAR_TONES: Record<ProgressTone, string> = {
  default: 'bg-primary',
  info: 'bg-blue-500',
  success: 'bg-emerald-500',
  warning: 'bg-amber-500',
  danger: 'bg-red-500',
};

const TRACK_SIZES: Record<NonNullable<ProgressProps['size']>, string> = {
  xs: 'h-1',
  sm: 'h-1.5',
  md: 'h-2.5',
};

export function Progress({
  value,
  max = 100,
  tone = 'default',
  size = 'sm',
  showLabel = false,
  label,
  className,
  ...props
}: ProgressProps) {
  const safeMax = max > 0 ? max : 100;
  const pct = Math.max(0, Math.min(100, Math.round((value / safeMax) * 100)));

  return (
    <div className={cn('w-full', className)} {...props}>
      {showLabel || label ? (
        <div className="mb-1 flex items-center justify-between gap-2 text-[11px] text-muted-foreground">
          <span className="truncate">{label ?? ''}</span>
          <span className="shrink-0 font-mono tabular-nums text-foreground">{pct}%</span>
        </div>
      ) : null}
      <div
        role="progressbar"
        aria-valuemin={0}
        aria-valuemax={safeMax}
        aria-valuenow={Math.max(0, Math.min(safeMax, value))}
        className={cn('w-full overflow-hidden rounded-full bg-muted', TRACK_SIZES[size])}
      >
        <div
          style={{ width: `${pct}%` }}
          className={cn('h-full rounded-full transition-[width] duration-300 ease-out', BAR_TONES[tone])}
        />
      </div>
    </div>
  );
}
