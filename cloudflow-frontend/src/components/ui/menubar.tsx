import * as React from 'react';
import { cn } from '@/lib/utils';

export function Menubar({ className, ...props }: React.HTMLAttributes<HTMLDivElement>) {
  return (
    <div
      role="menubar"
      className={cn(
        'flex h-12 shrink-0 items-center justify-between gap-3 border-b border-border bg-card px-3.5',
        className,
      )}
      {...props}
    />
  );
}

export function MenubarGroup({ className, ...props }: React.HTMLAttributes<HTMLDivElement>) {
  return <div className={cn('flex min-w-0 items-center gap-1.5', className)} {...props} />;
}

export function MenubarSeparator({ className }: { className?: string }) {
  return <div role="separator" className={cn('mx-1 h-4 w-px shrink-0 bg-border', className)} />;
}

export interface MenubarButtonProps extends React.ButtonHTMLAttributes<HTMLButtonElement> {
  active?: boolean;
  shortcut?: string;
}

export function MenubarButton({
  active = false,
  shortcut,
  className,
  children,
  ...props
}: MenubarButtonProps) {
  return (
    <button
      type="button"
      className={cn(
        'inline-flex h-8 items-center gap-1.5 rounded-[7px] px-2.5 text-[12px] font-medium transition-colors disabled:pointer-events-none disabled:opacity-45',
        active
          ? 'bg-primary/10 text-primary'
          : 'text-foreground/85 hover:bg-muted hover:text-foreground',
        className,
      )}
      {...props}
    >
      {children}
      {shortcut ? (
        <span className="ml-0.5 rounded bg-muted px-1 py-0.5 font-mono text-[10px] text-muted-foreground">
          {shortcut}
        </span>
      ) : null}
    </button>
  );
}
