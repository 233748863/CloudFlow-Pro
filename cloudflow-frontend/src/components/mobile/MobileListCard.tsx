import * as React from 'react';
import { Checkbox } from '@/components/ui/checkbox';
import { cn } from '@/lib/utils';

export interface MobileListCardField {
  key: string;
  label: React.ReactNode;
  value: React.ReactNode;
}

export interface MobileListCardProps {
  title: React.ReactNode;
  subtitle?: React.ReactNode;
  badge?: React.ReactNode;
  fields?: MobileListCardField[];
  actions?: React.ReactNode;
  selectable?: boolean;
  selected?: boolean;
  onSelectedChange?: (selected: boolean) => void;
  active?: boolean;
  onClick?: () => void;
  className?: string;
}

export function MobileListCard({
  title,
  subtitle,
  badge,
  fields = [],
  actions,
  selectable = false,
  selected = false,
  onSelectedChange,
  active = false,
  onClick,
  className,
}: MobileListCardProps) {
  return (
    <article
      data-slot="mobile-list-card"
      data-state={selected || active ? 'selected' : undefined}
      onClick={onClick}
      className={cn(
        'rounded-[12px] border border-border bg-card p-3.5 shadow-[0_1px_2px_rgba(0,0,0,0.03)] transition-colors',
        onClick && 'cursor-pointer active:bg-muted/40',
        (selected || active) && 'border-[var(--aui-primary)]/45 bg-[var(--brand-primary-soft)]/35 dark:bg-primary/10',
        className,
      )}
    >
      <div className="flex items-start justify-between gap-2.5">
        <div className="flex min-w-0 flex-1 items-start gap-2.5">
          {selectable ? (
            <div
              className="flex min-h-11 min-w-8 shrink-0 items-center justify-center -my-2 -ml-1"
              onClick={(event) => event.stopPropagation()}
            >
              <Checkbox
                checked={selected}
                onCheckedChange={(val) => onSelectedChange?.(Boolean(val))}
                aria-label="选择当前记录"
              />
            </div>
          ) : null}

          <div className="min-w-0 flex-1">
            <div className="text-[14px] font-medium leading-snug text-foreground break-words">
              {title}
            </div>
            {subtitle ? (
              <div className="mt-0.5 text-xs text-muted-foreground break-words">
                {subtitle}
              </div>
            ) : null}
          </div>
        </div>

        {badge ? <div className="shrink-0">{badge}</div> : null}
      </div>

      {fields.length > 0 ? (
        <dl className="mt-2.5 grid grid-cols-2 gap-x-3 gap-y-2 border-t border-border/60 pt-2.5 text-xs">
          {fields.map((field) => (
            <div key={field.key} className="min-w-0">
              <dt className="truncate text-[11px] text-muted-foreground">{field.label}</dt>
              <dd className="mt-0.5 break-words font-medium text-foreground">{field.value}</dd>
            </div>
          ))}
        </dl>
      ) : null}

      {actions ? (
        <div
          className="mt-3 flex flex-wrap items-center justify-end gap-2 border-t border-border/60 pt-2.5"
          onClick={(event) => event.stopPropagation()}
        >
          {actions}
        </div>
      ) : null}
    </article>
  );
}
