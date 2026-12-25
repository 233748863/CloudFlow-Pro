import * as React from 'react';
import { cn } from '@/lib/utils';

export function Empty({ className, ...props }: React.ComponentProps<'div'>) {
  return (
    <div
      data-slot="empty"
      className={cn(
        'flex flex-col items-center justify-center gap-2 rounded-[8px] px-6 py-10 text-center',
        className,
      )}
      {...props}
    />
  );
}

export function EmptyIcon({ className, ...props }: React.ComponentProps<'div'>) {
  return (
    <div
      data-slot="empty-icon"
      className={cn(
        'flex size-11 items-center justify-center rounded-[11px] bg-[#F4F4F4] text-[#737373] dark:bg-[#232326] dark:text-[#A1A1AA]',
        className,
      )}
      {...props}
    />
  );
}

export function EmptyTitle({ className, ...props }: React.ComponentProps<'div'>) {
  return (
    <div
      data-slot="empty-title"
      className={cn('text-[13px] font-semibold text-foreground', className)}
      {...props}
    />
  );
}

export function EmptyDescription({ className, ...props }: React.ComponentProps<'div'>) {
  return (
    <div
      data-slot="empty-description"
      className={cn('max-w-sm text-xs text-muted-foreground', className)}
      {...props}
    />
  );
}

export function EmptyAction({ className, ...props }: React.ComponentProps<'div'>) {
  return (
    <div
      data-slot="empty-content"
      className={cn('mt-1 flex items-center gap-2', className)}
      {...props}
    />
  );
}
