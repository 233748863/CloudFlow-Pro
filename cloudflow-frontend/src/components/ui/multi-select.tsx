import * as React from 'react';
import { IconCheck, IconChevronDown, IconSearch, IconX } from '@tabler/icons-react';
import { Popover, PopoverContent, PopoverTrigger } from '@/components/ui/popover';
import { Badge } from '@/components/ui/badge';
import { Input } from '@/components/ui/input';
import { Button } from '@/components/ui/button';
import { cn } from '@/lib/utils';

export interface MultiSelectOption {
  value: string;
  label: string;
  subLabel?: string;
  disabled?: boolean;
}

export interface MultiSelectProps {
  options: MultiSelectOption[];
  value: string[];
  onChange: (value: string[]) => void;
  placeholder?: string;
  emptyText?: string;
  maxTagCount?: number;
  disabled?: boolean;
  searchable?: boolean;
  className?: string;
}

export function MultiSelect({
  options,
  value = [],
  onChange,
  placeholder = '请选择…',
  emptyText = '暂无匹配项',
  maxTagCount = 3,
  disabled = false,
  searchable = true,
  className,
}: MultiSelectProps) {
  const [open, setOpen] = React.useState(false);
  const [keyword, setKeyword] = React.useState('');

  const optionMap = React.useMemo(() => {
    const map = new Map<string, MultiSelectOption>();
    for (const opt of options) {
      map.set(opt.value, opt);
    }
    return map;
  }, [options]);

  const filtered = React.useMemo(() => {
    const q = keyword.trim().toLowerCase();
    if (!q) return options;
    return options.filter(
      (o) =>
        o.label.toLowerCase().includes(q) ||
        o.value.toLowerCase().includes(q) ||
        (o.subLabel?.toLowerCase().includes(q) ?? false),
    );
  }, [keyword, options]);

  const toggleValue = (val: string) => {
    if (value.includes(val)) {
      onChange(value.filter((v) => v !== val));
    } else {
      onChange([...value, val]);
    }
  };

  const selectAll = () => {
    const enabled = filtered.filter((o) => !o.disabled).map((o) => o.value);
    const merged = Array.from(new Set([...value, ...enabled]));
    onChange(merged);
  };

  const visibleTags = value.slice(0, maxTagCount);
  const overflowCount = Math.max(0, value.length - maxTagCount);

  return (
    <Popover open={open} onOpenChange={(next) => !disabled && setOpen(next)}>
      <PopoverTrigger
        type="button"
        disabled={disabled}
        className={cn(
          'flex min-h-8 w-full items-center justify-between gap-1.5 rounded-[8px] border border-input bg-card px-2.5 py-1 text-left text-[13px] transition-colors hover:border-border focus:border-primary focus:outline-none disabled:cursor-not-allowed disabled:opacity-55',
          className,
        )}
      >
        <div className="flex min-w-0 flex-1 flex-wrap items-center gap-1">
          {value.length === 0 ? (
            <span className="truncate text-muted-foreground">{placeholder}</span>
          ) : (
            <>
              {visibleTags.map((v) => {
                const opt = optionMap.get(v);
                return (
                  <Badge
                    key={v}
                    tone="neutral"
                    className="max-w-[160px] gap-1 px-1.5 py-0 text-[11px] font-normal"
                  >
                    <span className="truncate">{opt?.label ?? v}</span>
                    {!disabled ? (
                      <span
                        role="button"
                        tabIndex={-1}
                        onClick={(e) => {
                          e.stopPropagation();
                          toggleValue(v);
                        }}
                        className="rounded-full p-0.5 hover:bg-foreground/10"
                      >
                        <IconX className="size-2.5" stroke={2} />
                      </span>
                    ) : null}
                  </Badge>
                );
              })}
              {overflowCount > 0 ? (
                <Badge tone="neutral" className="px-1.5 py-0 text-[11px]">
                  +{overflowCount}
                </Badge>
              ) : null}
            </>
          )}
        </div>
        <div className="flex shrink-0 items-center gap-1 text-muted-foreground">
          {value.length > 0 && !disabled ? (
            <span
              role="button"
              tabIndex={-1}
              onClick={(e) => {
                e.stopPropagation();
                onChange([]);
              }}
              className="rounded p-0.5 hover:bg-muted hover:text-foreground"
            >
              <IconX className="size-3.5" stroke={1.8} />
            </span>
          ) : null}
          <IconChevronDown className="size-3.5" stroke={1.75} />
        </div>
      </PopoverTrigger>
      <PopoverContent align="start" className="w-[300px] p-2">
        {searchable ? (
          <div className="relative mb-2">
            <IconSearch className="pointer-events-none absolute left-2.5 top-2 size-3.5 text-muted-foreground" />
            <Input
              value={keyword}
              onChange={(e) => setKeyword(e.target.value)}
              placeholder="搜索选项…"
              className="h-8 pl-8 text-xs"
            />
          </div>
        ) : null}
        <div className="mb-1.5 flex items-center justify-between px-1 text-[11px] text-muted-foreground">
          <span>已选 {value.length} 项</span>
          <div className="flex items-center gap-1">
            <Button type="button" variant="ghost" size="sm" className="h-6 px-1.5 text-[11px]" onClick={selectAll}>
              全选
            </Button>
            <Button
              type="button"
              variant="ghost"
              size="sm"
              className="h-6 px-1.5 text-[11px]"
              onClick={() => onChange([])}
            >
              清空
            </Button>
          </div>
        </div>
        <div className="max-h-56 space-y-0.5 overflow-y-auto pr-0.5">
          {filtered.length === 0 ? (
            <div className="py-6 text-center text-xs text-muted-foreground">{emptyText}</div>
          ) : (
            filtered.map((opt) => {
              const checked = value.includes(opt.value);
              return (
                <button
                  key={opt.value}
                  type="button"
                  disabled={opt.disabled}
                  onClick={() => toggleValue(opt.value)}
                  className={cn(
                    'flex w-full items-center gap-2 rounded-[6px] px-2 py-1.5 text-left text-xs transition-colors hover:bg-muted disabled:opacity-45',
                    checked && 'bg-primary/8 text-foreground',
                  )}
                >
                  <span
                    className={cn(
                      'flex size-4 shrink-0 items-center justify-center rounded-[4px] border',
                      checked
                        ? 'border-primary bg-primary text-primary-foreground'
                        : 'border-input bg-card',
                    )}
                  >
                    {checked ? <IconCheck className="size-3" stroke={2.4} /> : null}
                  </span>
                  <div className="min-w-0 flex-1">
                    <div className="truncate font-medium">{opt.label}</div>
                    {opt.subLabel ? (
                      <div className="truncate text-[11px] text-muted-foreground">{opt.subLabel}</div>
                    ) : null}
                  </div>
                </button>
              );
            })
          )}
        </div>
      </PopoverContent>
    </Popover>
  );
}
