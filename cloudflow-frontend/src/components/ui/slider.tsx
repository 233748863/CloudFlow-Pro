import * as React from 'react';
import { cn } from '@/lib/utils';

export interface SliderProps {
  value: number;
  onChange?: (value: number) => void;
  min?: number;
  max?: number;
  step?: number;
  disabled?: boolean;
  showValue?: boolean;
  unit?: string;
  className?: string;
}

export function Slider({
  value,
  onChange,
  min = 0,
  max = 100,
  step = 1,
  disabled = false,
  showValue = true,
  unit = '',
  className,
}: SliderProps) {
  const safeVal = Number.isFinite(value) ? Math.max(min, Math.min(max, value)) : min;
  const pct = max > min ? ((safeVal - min) / (max - min)) * 100 : 0;

  return (
    <div className={cn('flex items-center gap-3', className)}>
      <div className="relative flex flex-1 items-center">
        <div className="pointer-events-none h-1.5 w-full overflow-hidden rounded-full bg-muted">
          <div style={{ width: `${pct}%` }} className="h-full rounded-full bg-primary" />
        </div>
        <input
          type="range"
          min={min}
          max={max}
          step={step}
          value={safeVal}
          disabled={disabled}
          onChange={(e) => onChange?.(Number(e.target.value))}
          className="absolute inset-0 h-5 w-full cursor-pointer appearance-none bg-transparent accent-primary disabled:cursor-not-allowed"
        />
      </div>
      {showValue ? (
        <span className="min-w-[44px] text-right font-mono text-xs tabular-nums text-foreground">
          {safeVal}
          {unit}
        </span>
      ) : null}
    </div>
  );
}
