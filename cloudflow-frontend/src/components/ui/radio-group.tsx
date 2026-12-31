import * as React from 'react';
import { cn } from '@/lib/utils';

export interface RadioGroupOption {
  value: string;
  label: string;
  description?: string;
  disabled?: boolean;
}

export interface RadioGroupProps {
  options: RadioGroupOption[];
  value?: string;
  onChange?: (value: string) => void;
  name?: string;
  orientation?: 'horizontal' | 'vertical';
  variant?: 'default' | 'card';
  disabled?: boolean;
  className?: string;
}

export function RadioGroup({
  options,
  value,
  onChange,
  name,
  orientation = 'horizontal',
  variant = 'default',
  disabled = false,
  className,
}: RadioGroupProps) {
  const autoName = React.useId();
  const groupName = name ?? autoName;

  return (
    <div
      role="radiogroup"
      className={cn(
        orientation === 'horizontal' ? 'flex flex-wrap items-center gap-2.5' : 'flex flex-col gap-2',
        className,
      )}
    >
      {options.map((opt) => {
        const checked = value === opt.value;
        const isDisabled = disabled || opt.disabled;
        return (
          <label
            key={opt.value}
            className={cn(
              'inline-flex cursor-pointer select-none items-start gap-2 text-[13px] transition-colors',
              isDisabled && 'cursor-not-allowed opacity-50',
              variant === 'card' &&
                cn(
                  'w-full rounded-[10px] border p-3',
                  checked
                    ? 'border-primary bg-primary/5 text-foreground'
                    : 'border-border bg-card hover:border-border/80 hover:bg-muted/30',
                ),
            )}
          >
            <input
              type="radio"
              name={groupName}
              value={opt.value}
              checked={checked}
              disabled={isDisabled}
              onChange={() => onChange?.(opt.value)}
              className="sr-only"
            />
            <span
              className={cn(
                'mt-0.5 flex size-4 shrink-0 items-center justify-center rounded-full border transition-colors',
                checked ? 'border-primary bg-primary' : 'border-input bg-card',
              )}
            >
              {checked ? <span className="size-1.5 rounded-full bg-primary-foreground" /> : null}
            </span>
            <span className="min-w-0 flex-1">
              <span className="block font-medium leading-5 text-foreground">{opt.label}</span>
              {opt.description ? (
                <span className="mt-0.5 block text-xs leading-relaxed text-muted-foreground">{opt.description}</span>
              ) : null}
            </span>
          </label>
        );
      })}
    </div>
  );
}
