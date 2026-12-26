import * as React from 'react';
import { cn } from '@/lib/utils';

/*
 * 源自 ui-vault affectui/progress-tracker：
 * 自绘勾选动画进度清单——扫光进度条、滚动计数字、SVG 路径自绘对勾与划除微动效。
 * 支持只读门禁展示（未传 onToggle 时默认只读）及顺序步骤约束（sequential）。
 */

export interface ProgressTrackerStep {
  id: string;
  label: string;
  done?: boolean;
  disabled?: boolean;
  meta?: string;
}

export interface ProgressTrackerProps {
  title?: string;
  steps: ProgressTrackerStep[];
  onToggle?: (step: ProgressTrackerStep, nextDone: boolean) => void;
  /** 是否只读展示；未传 onToggle 时默认 true，避免无业务绑定的假勾选 */
  readOnly?: boolean;
  /** 顺序门禁模式：前置步骤未完成时后续步骤不可处于已完成状态；取消某步时级联取消后续步骤 */
  sequential?: boolean;
  className?: string;
}

export function ProgressTracker({
  title = '推进清单',
  steps,
  onToggle,
  readOnly,
  sequential = false,
  className,
}: ProgressTrackerProps) {
  const effectiveReadOnly = readOnly ?? !onToggle;

  const resolvedStates = React.useMemo(() => {
    const flags: boolean[] = [];
    for (let i = 0; i < steps.length; i += 1) {
      const raw = Boolean(steps[i].done);
      flags.push(sequential && i > 0 ? flags[i - 1] && raw : raw);
    }
    return flags;
  }, [steps, sequential]);

  const total = steps.length;
  const doneCount = resolvedStates.filter(Boolean).length;
  const progress = total > 0 ? doneCount / total : 0;

  const handleToggle = (index: number) => {
    if (effectiveReadOnly || !onToggle) return;
    const step = steps[index];
    if (!step || step.disabled) return;
    const next = !resolvedStates[index];
    if (sequential) {
      if (!next) {
        // 顺序门禁：取消当前步骤时级联通知取消后续已勾选步骤
        for (let i = steps.length - 1; i >= index; i -= 1) {
          if (resolvedStates[i] && !steps[i].disabled) {
            onToggle(steps[i], false);
          }
        }
      } else {
        // 顺序门禁：勾选当前步骤时先完成前置未勾选步骤
        for (let i = 0; i <= index; i += 1) {
          if (!resolvedStates[i] && !steps[i].disabled) {
            onToggle(steps[i], true);
          }
        }
      }
      return;
    }
    onToggle(step, next);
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
        {steps.map((step, index) => {
          const checked = resolvedStates[index];
          const stepContent = (
            <>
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
            </>
          );

          return (
            <li key={step.id}>
              {effectiveReadOnly ? (
                <div
                  className="cf-pt__step cf-pt__step--readonly"
                  data-checked={checked ? 'true' : 'false'}
                >
                  {stepContent}
                </div>
              ) : (
                <button
                  type="button"
                  role="checkbox"
                  aria-checked={checked}
                  disabled={step.disabled}
                  className="cf-pt__step"
                  onClick={() => handleToggle(index)}
                >
                  {stepContent}
                </button>
              )}
            </li>
          );
        })}
      </ul>
    </div>
  );
}
