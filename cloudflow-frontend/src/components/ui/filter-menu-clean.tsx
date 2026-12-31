import * as React from 'react';
import { IconCheck, IconFilter, IconRotateClockwise, IconX } from '@tabler/icons-react';
import { Popover, PopoverContent, PopoverTrigger } from '@/components/ui/popover';
import { Button } from '@/components/ui/button';
import { Badge } from '@/components/ui/badge';
import { cn } from '@/lib/utils';

export interface FilterFacetOption {
  value: string;
  label: string;
}

export interface FilterFacet {
  key: string;
  label: string;
  options: FilterFacetOption[];
}

export interface FilterMenuCleanProps {
  facets: FilterFacet[];
  values: Record<string, string | undefined>;
  onChange: (key: string, value: string | undefined) => void;
  onReset: () => void;
  buttonLabel?: string;
  className?: string;
}

export function FilterMenuClean({
  facets,
  values,
  onChange,
  onReset,
  buttonLabel = '组合筛选',
  className,
}: FilterMenuCleanProps) {
  const [open, setOpen] = React.useState(false);

  const activeEntries = React.useMemo(() => {
    const entries: Array<{ key: string; facetLabel: string; valueLabel: string }> = [];
    for (const facet of facets) {
      const current = values[facet.key];
      if (!current) continue;
      const opt = facet.options.find((o) => o.value === current);
      entries.push({
        key: facet.key,
        facetLabel: facet.label,
        valueLabel: opt?.label ?? current,
      });
    }
    return entries;
  }, [facets, values]);

  return (
    <div className={cn('flex flex-wrap items-center gap-1.5', className)}>
      <Popover open={open} onOpenChange={setOpen}>
        <PopoverTrigger
          type="button"
          className="inline-flex h-8 items-center gap-1.5 rounded-[8px] border border-border bg-card px-2.5 text-xs font-medium text-foreground transition-colors hover:bg-muted/60"
        >
          <IconFilter className="size-3.5" stroke={1.75} />
          <span>{buttonLabel}</span>
          {activeEntries.length > 0 ? (
            <Badge tone="neutral" className="h-4 px-1 font-mono text-[10px]">
              {activeEntries.length}
            </Badge>
          ) : null}
        </PopoverTrigger>
        <PopoverContent align="start" className="w-[340px] p-3">
          <div className="mb-2.5 flex items-center justify-between border-b border-border pb-2">
            <span className="text-xs font-semibold text-foreground">多维筛选</span>
            {activeEntries.length > 0 ? (
              <Button type="button" variant="ghost" size="sm" className="h-6 px-2 text-[11px]" onClick={onReset}>
                <IconRotateClockwise className="mr-1 size-3" />
                重置全部
              </Button>
            ) : null}
          </div>
          <div className="max-h-80 space-y-3 overflow-y-auto pr-0.5">
            {facets.map((facet) => {
              const selected = values[facet.key];
              return (
                <div key={facet.key} className="space-y-1.5">
                  <div className="text-[11px] font-medium text-muted-foreground">{facet.label}</div>
                  <div className="flex flex-wrap gap-1.5">
                    {facet.options.map((opt) => {
                      const active = selected === opt.value;
                      return (
                        <button
                          key={opt.value}
                          type="button"
                          onClick={() => onChange(facet.key, active ? undefined : opt.value)}
                          className={cn(
                            'inline-flex items-center gap-1 rounded-[7px] border px-2 py-1 text-xs transition-colors',
                            active
                              ? 'border-primary bg-primary/10 font-medium text-primary'
                              : 'border-border bg-card text-foreground/80 hover:bg-muted/60',
                          )}
                        >
                          {active ? <IconCheck className="size-3" stroke={2.4} /> : null}
                          {opt.label}
                        </button>
                      );
                    })}
                  </div>
                </div>
              );
            })}
          </div>
        </PopoverContent>
      </Popover>

      {activeEntries.map((entry) => (
        <Badge key={entry.key} tone="neutral" className="h-7 gap-1 px-2 text-xs font-normal">
          <span className="text-muted-foreground">{entry.facetLabel}:</span>
          <span className="font-medium text-foreground">{entry.valueLabel}</span>
          <button
            type="button"
            onClick={() => onChange(entry.key, undefined)}
            className="ml-0.5 rounded-full p-0.5 hover:bg-foreground/10"
          >
            <IconX className="size-3" />
          </button>
        </Badge>
      ))}
    </div>
  );
}
