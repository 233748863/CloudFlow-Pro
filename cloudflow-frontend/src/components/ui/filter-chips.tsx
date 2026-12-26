import * as React from 'react';
import { cn } from '@/lib/utils';

export interface FilterChipOption<T extends string = string> {
  value: T;
  label: string;
  count?: number;
  tone?: 'default' | 'warning' | 'danger' | 'success';
}

export interface FilterChipsProps<T extends string = string> {
  options: FilterChipOption<T>[];
  value: T;
  onChange: (value: T) => void;
  className?: string;
}

export function FilterChips<T extends string = string>({
  options,
  value,
  onChange,
  className,
}: FilterChipsProps<T>) {
  return (
    <div
      data-slot="filter-chips"
      role="tablist"
      className={cn(
        'inline-flex max-w-full items-center gap-1 overflow-x-auto py-0.5 [scrollbar-width:none] [&::-webkit-scrollbar]:hidden',
        className,
      )}
    >
      {options.map((opt) => {
        const active = opt.value === value;
        return (
          <button
            key={opt.value}
            type="button"
            role="tab"
            aria-selected={active}
            data-slot="filter-chips-item"
            data-active={active || undefined}
            onClick={() => onChange(opt.value)}
            className={cn(
              'inline-flex h-7 shrink-0 cursor-pointer items-center gap-1.5 rounded-[8px] px-2.5 text-xs font-medium whitespace-nowrap transition-colors outline-none focus-visible:ring-2 focus-visible:ring-ring/40',
              active
                ? 'bg-[var(--aui-primary)] text-[var(--aui-on-primary)]'
                : 'bg-[#F4F4F4] text-[#525252] hover:bg-[#EAEAEA] hover:text-[#171717] dark:bg-[#232326] dark:text-[#A1A1AA] dark:hover:bg-[#2C2C30] dark:hover:text-[#F4F4F5]',
            )}
          >
            <span>{opt.label}</span>
            {typeof opt.count === 'number' ? (
              <span
                className={cn(
                  'inline-flex min-w-4 items-center justify-center rounded-full px-1 text-[11px] font-medium tabular-nums',
                  active
                    ? 'bg-white/20 text-[var(--aui-on-primary)] dark:bg-black/15'
                    : opt.tone === 'danger' && opt.count > 0
                      ? 'bg-red-50 text-red-600'
                      : opt.tone === 'warning' && opt.count > 0
                        ? 'bg-amber-50 text-amber-700'
                        : 'bg-muted text-muted-foreground',
                )}
              >
                {opt.count}
              </span>
            ) : null}
          </button>
        );
      })}
    </div>
  );
}
