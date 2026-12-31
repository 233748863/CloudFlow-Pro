import * as React from 'react';
import {
  IconCheck,
  IconChevronDown,
  IconChevronRight,
  IconClock,
  IconCornerDownRight,
  IconLoader2,
  IconMinus,
  IconSignature,
  IconX,
} from '@tabler/icons-react';
import { Badge } from '@/components/ui/badge';
import { Button } from '@/components/ui/button';
import { cn } from '@/lib/utils';

export type AgentTrailState = 'done' | 'running' | 'waiting' | 'failed' | 'declined' | 'pending' | 'skipped';

export interface AgentTrailStep {
  id: string;
  title: string;
  subtitle?: string;
  state: AgentTrailState;
  actorName?: string;
  actorDept?: string;
  onBehalfOf?: string;
  timestamp?: string;
  durationText?: string;
  comment?: string;
  tag?: string;
  signatureUrl?: string;
  verifiedLabel?: string;
  substeps?: Array<{ id: string; text: string; meta?: string }>;
  extraSlot?: React.ReactNode;
}

export interface AgentTrailProps {
  title?: string;
  steps: AgentTrailStep[];
  compact?: boolean;
  onApproveStep?: (step: AgentTrailStep) => void;
  onDeclineStep?: (step: AgentTrailStep) => void;
  emptyText?: string;
  className?: string;
}

const STATE_BADGE: Record<AgentTrailState, { label: string; cls: string }> = {
  done: { label: '已完成', cls: 'bg-emerald-500/12 text-emerald-700 dark:text-emerald-400' },
  running: { label: '处理中', cls: 'bg-blue-500/12 text-blue-700 dark:text-blue-400' },
  waiting: { label: '待审批', cls: 'bg-amber-500/12 text-amber-700 dark:text-amber-400' },
  failed: { label: '已驳回', cls: 'bg-red-500/12 text-red-700 dark:text-red-400' },
  declined: { label: '已终止', cls: 'bg-red-500/12 text-red-700 dark:text-red-400' },
  pending: { label: '待流转', cls: 'bg-muted text-muted-foreground' },
  skipped: { label: '已跳过', cls: 'bg-muted text-muted-foreground line-through' },
};

function StateGlyph({ state }: { state: AgentTrailState }) {
  switch (state) {
    case 'done':
      return (
        <span className="flex size-5 items-center justify-center rounded-full bg-emerald-500/15 text-emerald-600 dark:text-emerald-400">
          <IconCheck className="size-3" stroke={2.4} />
        </span>
      );
    case 'running':
      return (
        <span className="flex size-5 items-center justify-center rounded-full bg-blue-500/15 text-blue-600 dark:text-blue-400">
          <IconLoader2 className="size-3 animate-spin" stroke={2.2} />
        </span>
      );
    case 'waiting':
      return (
        <span className="flex size-5 items-center justify-center rounded-full bg-amber-500/15 text-amber-600 dark:text-amber-400">
          <IconClock className="size-3" stroke={2.2} />
        </span>
      );
    case 'failed':
    case 'declined':
      return (
        <span className="flex size-5 items-center justify-center rounded-full bg-red-500/15 text-red-600 dark:text-red-400">
          <IconX className="size-3" stroke={2.4} />
        </span>
      );
    case 'skipped':
      return (
        <span className="flex size-5 items-center justify-center rounded-full bg-muted text-muted-foreground">
          <IconMinus className="size-3" stroke={2.2} />
        </span>
      );
    default:
      return (
        <span className="flex size-5 items-center justify-center rounded-full border border-dashed border-muted-foreground/50 bg-card">
          <span className="size-1.5 rounded-full bg-muted-foreground/50" />
        </span>
      );
  }
}

export function AgentTrail({
  title,
  steps,
  compact = false,
  onApproveStep,
  onDeclineStep,
  emptyText = '暂无审批流转轨迹',
  className,
}: AgentTrailProps) {
  const [expanded, setExpanded] = React.useState<Record<string, boolean>>({});

  if (steps.length === 0) {
    return (
      <div className={cn('rounded-[12px] border border-border bg-card p-6 text-center text-xs text-muted-foreground', className)}>
        {emptyText}
      </div>
    );
  }

  return (
    <div className={cn('rounded-[12px] border border-border bg-card', compact ? 'p-3' : 'p-4', className)}>
      {title ? (
        <div className="mb-3 flex items-center justify-between border-b border-border/70 pb-2.5">
          <span className="text-[13px] font-semibold text-foreground">{title}</span>
          <span className="font-mono text-[11px] text-muted-foreground">
            {steps.filter((s) => s.state === 'done').length}/{steps.length}
          </span>
        </div>
      ) : null}

      <div className="relative space-y-0">
        {steps.map((step, index) => {
          const isLast = index === steps.length - 1;
          const badge = STATE_BADGE[step.state];
          const hasSubs = Boolean(step.substeps && step.substeps.length > 0);
          const isOpen = expanded[step.id] ?? (step.state === 'running' || step.state === 'waiting');

          return (
            <div key={step.id} className="relative flex gap-3 pb-4 last:pb-0">
              {!isLast ? (
                <div
                  className={cn(
                    'absolute left-[9.5px] top-6 bottom-0 w-px',
                    step.state === 'done' ? 'bg-emerald-500/40' : 'bg-border',
                  )}
                />
              ) : null}

              <div className="relative z-10 mt-0.5 shrink-0">
                <StateGlyph state={step.state} />
              </div>

              <div className="min-w-0 flex-1">
                <div className="flex flex-wrap items-center justify-between gap-2">
                  <div className="flex min-w-0 flex-wrap items-center gap-1.5">
                    <span
                      className={cn(
                        'text-[13px] font-medium text-foreground',
                        step.state === 'skipped' && 'text-muted-foreground line-through',
                      )}
                    >
                      {step.title}
                    </span>
                    <Badge tone="neutral" className={cn('h-5 px-1.5 text-[10px] font-medium', badge.cls)}>
                      {step.tag ?? badge.label}
                    </Badge>
                    {step.verifiedLabel ? (
                      <Badge tone="neutral" className="h-5 px-1.5 text-[10px] font-normal">
                        {step.verifiedLabel}
                      </Badge>
                    ) : null}
                  </div>
                  <div className="flex shrink-0 items-center gap-2 text-[11px] text-muted-foreground">
                    {step.durationText ? <span className="font-mono">{step.durationText}</span> : null}
                    {step.timestamp ? <span className="font-mono">{step.timestamp}</span> : null}
                  </div>
                </div>

                {step.actorName || step.subtitle ? (
                  <div className="mt-1 flex flex-wrap items-center gap-x-2 gap-y-0.5 text-xs text-muted-foreground">
                    {step.actorName ? (
                      <span className="font-medium text-foreground/85">
                        {step.actorName}
                        {step.actorDept ? ` · ${step.actorDept}` : ''}
                      </span>
                    ) : null}
                    {step.onBehalfOf ? (
                      <span className="rounded bg-amber-500/10 px-1.5 py-0.5 text-[11px] text-amber-700 dark:text-amber-400">
                        代理 {step.onBehalfOf}
                      </span>
                    ) : null}
                    {step.subtitle ? <span>{step.subtitle}</span> : null}
                  </div>
                ) : null}

                {step.comment ? (
                  <div className="mt-2 rounded-[8px] border border-border/70 bg-muted/35 px-3 py-2 text-xs leading-relaxed text-foreground/90">
                    {step.comment}
                  </div>
                ) : null}

                {step.signatureUrl ? (
                  <div className="mt-2 inline-flex items-center gap-2 rounded-[8px] border border-border bg-card px-2.5 py-1.5">
                    <IconSignature className="size-3.5 text-muted-foreground" />
                    <img
                      src={step.signatureUrl}
                      alt="电子手写签名"
                      className="h-8 max-w-[140px] object-contain"
                    />
                  </div>
                ) : null}

                {step.extraSlot ? <div className="mt-2">{step.extraSlot}</div> : null}

                {hasSubs ? (
                  <div className="mt-1.5">
                    <button
                      type="button"
                      onClick={() => setExpanded((prev) => ({ ...prev, [step.id]: !isOpen }))}
                      className="inline-flex items-center gap-1 text-[11px] font-medium text-muted-foreground hover:text-foreground"
                    >
                      {isOpen ? <IconChevronDown className="size-3" /> : <IconChevronRight className="size-3" />}
                      {step.substeps?.length} 条明细
                    </button>
                    {isOpen ? (
                      <div className="mt-1.5 space-y-1 border-l border-border pl-2.5">
                        {step.substeps?.map((sub) => (
                          <div key={sub.id} className="flex items-center justify-between gap-2 text-xs">
                            <span className="flex items-center gap-1.5 text-foreground/85">
                              <IconCornerDownRight className="size-3 shrink-0 text-muted-foreground" />
                              {sub.text}
                            </span>
                            {sub.meta ? <span className="shrink-0 font-mono text-[11px] text-muted-foreground">{sub.meta}</span> : null}
                          </div>
                        ))}
                      </div>
                    ) : null}
                  </div>
                ) : null}

                {step.state === 'waiting' && (onApproveStep || onDeclineStep) ? (
                  <div className="mt-2 flex items-center gap-2">
                    {onApproveStep ? (
                      <Button type="button" size="sm" className="h-7 px-2.5 text-xs" onClick={() => onApproveStep(step)}>
                        同意
                      </Button>
                    ) : null}
                    {onDeclineStep ? (
                      <Button
                        type="button"
                        variant="outline"
                        size="sm"
                        className="h-7 px-2.5 text-xs text-destructive hover:text-destructive"
                        onClick={() => onDeclineStep(step)}
                      >
                        驳回
                      </Button>
                    ) : null}
                  </div>
                ) : null}
              </div>
            </div>
          );
        })}
      </div>
    </div>
  );
}
