import * as React from 'react';
import { IconCheck } from '@tabler/icons-react';
import { Button } from '@/components/ui/button';
import { cn } from '@/lib/utils';

export interface StepperFormStep {
  key: string;
  title: string;
  description?: string;
}

export interface StepperFormProps {
  steps: StepperFormStep[];
  activeIndex: number;
  onStepChange: (index: number) => void;
  children: React.ReactNode;
  canNext?: boolean;
  loading?: boolean;
  nextLabel?: string;
  finishLabel?: string;
  onFinish?: () => void;
  className?: string;
}

export function StepperForm({
  steps,
  activeIndex,
  onStepChange,
  children,
  canNext = true,
  loading = false,
  nextLabel = '下一步',
  finishLabel = '确认执行',
  onFinish,
  className,
}: StepperFormProps) {
  const isFirst = activeIndex <= 0;
  const isLast = activeIndex >= steps.length - 1;

  return (
    <div className={cn('flex flex-col gap-4', className)}>
      <ol className="grid gap-2 sm:grid-cols-3">
        {steps.map((step, idx) => {
          const done = idx < activeIndex;
          const active = idx === activeIndex;
          return (
            <li
              key={step.key}
              className={cn(
                'flex items-start gap-2.5 rounded-[10px] border p-3 transition-colors',
                active
                  ? 'border-primary bg-primary/5'
                  : done
                    ? 'border-emerald-500/35 bg-emerald-500/5'
                    : 'border-border bg-card',
              )}
            >
              <span
                className={cn(
                  'mt-0.5 flex size-5 shrink-0 items-center justify-center rounded-full text-[11px] font-semibold',
                  done
                    ? 'bg-emerald-500 text-white'
                    : active
                      ? 'bg-primary text-primary-foreground'
                      : 'bg-muted text-muted-foreground',
                )}
              >
                {done ? <IconCheck className="size-3" stroke={2.6} /> : idx + 1}
              </span>
              <div className="min-w-0">
                <div className="truncate text-xs font-semibold text-foreground">{step.title}</div>
                {step.description ? (
                  <div className="mt-0.5 truncate text-[11px] text-muted-foreground">{step.description}</div>
                ) : null}
              </div>
            </li>
          );
        })}
      </ol>

      <div className="min-h-[200px]">{children}</div>

      <div className="flex items-center justify-between border-t border-border pt-3">
        <Button
          type="button"
          variant="outline"
          size="sm"
          disabled={isFirst || loading}
          onClick={() => onStepChange(Math.max(0, activeIndex - 1))}
        >
          上一步
        </Button>
        <div className="flex items-center gap-2">
          {!isLast ? (
            <Button
              type="button"
              size="sm"
              disabled={!canNext || loading}
              onClick={() => onStepChange(Math.min(steps.length - 1, activeIndex + 1))}
            >
              {nextLabel}
            </Button>
          ) : (
            <Button type="button" size="sm" disabled={!canNext || loading} onClick={() => onFinish?.()}>
              {finishLabel}
            </Button>
          )}
        </div>
      </div>
    </div>
  );
}
