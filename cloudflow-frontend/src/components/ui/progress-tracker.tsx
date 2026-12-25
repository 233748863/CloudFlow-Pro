import * as React from 'react';
import { cn } from '@/lib/utils';

/*
 * 源自 ui-vault affectui/progress-tracker：
 * 自绘勾选动画进度清单——扫光进度条、滚动计数字、SVG 路径自绘对勾与划除微动效。
 */

export interface ProgressTrackerStep {
  id: string;
  label: string;
  done?: boolean;
  meta?: string;
}

export interface ProgressTrackerProps {
  title?: string;
  steps: ProgressTrackerStep[];
  onToggle?: (step: ProgressTrackerStep, nextDone: boolean) => void;
  className?: string;
}

export function ProgressTracker({
  title = '推进清单',
  steps,
  onToggle,
  className,
}: ProgressTrackerProps) {
  const [localDone, setLocalDone] = React.useState<Record<string, boolean>>({});

  const isDone = (step: ProgressTrackerStep) =>
    localDone[step.id] !== undefined ? localDone[step.id] : Boolean(step.done);

  const total = steps.length;
  const doneCount = steps.filter((s) => isDone(s)).length;
  const progress = total > 0 ? doneCount / total : 0;

  const toggle = (step: ProgressTrackerStep) => {
    const next = !isDone(step);
    setLocalDone((prev) => ({ ...prev, [step.id]: next }));
    onToggle?.(step, next);
  };

  return (
    <div
      data-slot="progress-tracker"
      data-complete={total > 0 && doneCount === total ? 'true' : undefined}
      className={cn('cf-pt', className)}
    >
      <div className="cf-pt__head">
        <h3 className="cf-pt__title">{title}</h3>
        <span className="cf-pt__count tabular-nums">
          <span key={doneCount} className="cf-pt__digit">
            {doneCount}
          </span>
          /{total}
        </span>
      </div>

      <div
        className="cf-pt__bar"
        role="progressbar"
        aria-label={title}
        aria-valuemin={0}
        aria-valuemax={total}
        aria-valuenow={doneCount}
      >
        <span className="cf-pt__fill" style={{ transform: `scaleX(${progress})` }}>
          <span key={doneCount} className="cf-pt__shine" />
        </span>
      </div>

      <ul className="cf-pt__list">
        {steps.map((step) => {
          const checked = isDone(step);
          return (
            <li key={step.id}>
              <button
                type="button"
                role="checkbox"
                aria-checked={checked}
                className="cf-pt__step"
                onClick={() => toggle(step)}
              >
                <span className="cf-pt__check" aria-hidden="true">
                  <svg viewBox="0 0 24 24">
                    <path d="M6.5 12.5l3.5 3.5 7.5-8" pathLength={1} />
                  </svg>
                </span>
                <span className="cf-pt__label">
                  <span>{step.label}</span>
                </span>
                {step.meta ? (
                  <span className="shrink-0 text-[11px] text-muted-foreground tabular-nums">
                    {step.meta}
                  </span>
                ) : null}
              </button>
            </li>
          );
        })}
      </ul>
    </div>
  );
}
