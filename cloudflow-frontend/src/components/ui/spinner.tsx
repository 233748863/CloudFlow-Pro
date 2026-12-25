import * as React from 'react';
import { IconCheck, IconLoader2 } from '@tabler/icons-react';
import { cn } from '@/lib/utils';

export function Spinner({
  className,
  ...props
}: React.ComponentProps<'span'>) {
  return (
    <span
      data-slot="spinner"
      role="status"
      aria-label="加载中"
      className={cn('inline-flex items-center justify-center', className)}
      {...props}
    >
      <IconLoader2 className="size-4 animate-spin text-primary" stroke={1.75} />
    </span>
  );
}

export function StatusBadge({
  state = 'loading',
  label,
}: {
  state?: 'loading' | 'done';
  label?: string;
}) {
  return (
    <span
      data-slot="status-badge"
      data-state={state}
      role="img"
      aria-label={label ?? (state === 'done' ? '完成' : '处理中')}
      className={cn(
        'inline-flex size-4 items-center justify-center rounded-full transition-colors',
        state === 'done' ? 'bg-success text-white' : 'text-primary',
      )}
    >
      {state === 'done' ? (
        <IconCheck className="size-3" stroke={2.4} />
      ) : (
        <IconLoader2 className="size-4 animate-spin" stroke={2} />
      )}
    </span>
  );
}
