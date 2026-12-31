import * as React from 'react';
import { IconArrowRight, IconCalendar, IconEdit, IconTrash } from '@tabler/icons-react';
import { Badge } from '@/components/ui/badge';
import { Button } from '@/components/ui/button';
import { Progress } from '@/components/ui/progress';
import { Switch } from '@/components/ui/switch';
import { Empty, EmptyDescription, EmptyTitle } from '@/components/ui/empty';
import { cn } from '@/lib/utils';

export interface DelegateBoardRule {
  ruleId: string;
  principalName: string;
  agentName: string;
  agentMode: 'AGENT' | 'AGENT_ASSIST' | string;
  definitionNames: string[];
  startTime?: string;
  endTime?: string;
  reason?: string;
  status: 'ACTIVE' | 'DISABLED' | string;
  activeNow?: boolean;
  agentTodoLoad?: number;
}

export interface DelegateBoardProps {
  rules: DelegateBoardRule[];
  onEdit: (rule: DelegateBoardRule) => void;
  onToggleStatus: (rule: DelegateBoardRule, active: boolean) => void;
  onDelete: (rule: DelegateBoardRule) => void;
  className?: string;
}

export function DelegateBoard({ rules, onEdit, onToggleStatus, onDelete, className }: DelegateBoardProps) {
  if (rules.length === 0) {
    return (
      <div className={cn('rounded-[12px] border border-border bg-card py-12', className)}>
        <Empty>
          <EmptyTitle>尚未设置审批代理规则</EmptyTitle>
          <EmptyDescription>休假或出差期间可将指定流程委托给同事代审或协办</EmptyDescription>
        </Empty>
      </div>
    );
  }

  return (
    <div className={cn('space-y-2.5', className)}>
      {rules.map((rule) => {
        const isActive = rule.status === 'ACTIVE';
        const load = rule.agentTodoLoad ?? 0;
        const loadTone = load >= 20 ? 'danger' : load >= 10 ? 'warning' : 'success';

        return (
          <div
            key={rule.ruleId}
            className={cn(
              'rounded-[12px] border p-3.5 transition-colors',
              rule.activeNow ? 'border-primary/40 bg-primary/5' : 'border-border bg-card',
            )}
          >
            <div className="flex flex-wrap items-center justify-between gap-2">
              <div className="flex flex-wrap items-center gap-2 text-[13px] font-semibold text-foreground">
                <span>{rule.principalName || '本人'}</span>
                <IconArrowRight className="size-3.5 text-muted-foreground" />
                <span className="text-primary">{rule.agentName}</span>
                <Badge tone="neutral" className="h-5 px-1.5 text-[10px]">
                  {rule.agentMode === 'AGENT_ASSIST' ? '协办意见' : '全权代理'}
                </Badge>
                {rule.activeNow ? (
                  <Badge className="h-5 bg-emerald-500/15 px-1.5 text-[10px] text-emerald-700 hover:bg-emerald-500/20 dark:text-emerald-400">
                    生效中
                  </Badge>
                ) : (
                  <Badge tone="neutral" className="h-5 px-1.5 text-[10px]">
                    {isActive ? '未到生效窗' : '已停用'}
                  </Badge>
                )}
              </div>

              <div className="flex items-center gap-1.5">
                <Switch
                  checked={isActive}
                  onCheckedChange={(checked) => onToggleStatus(rule, checked)}
                />
                <Button type="button" variant="ghost" size="icon" className="size-7" onClick={() => onEdit(rule)}>
                  <IconEdit className="size-3.5" />
                </Button>
                <Button
                  type="button"
                  variant="ghost"
                  size="icon"
                  className="size-7 text-muted-foreground hover:text-destructive"
                  onClick={() => onDelete(rule)}
                >
                  <IconTrash className="size-3.5" />
                </Button>
              </div>
            </div>

            <div className="mt-2 flex flex-wrap items-center gap-2 text-xs text-muted-foreground">
              <span className="inline-flex items-center gap-1 font-mono">
                <IconCalendar className="size-3.5" />
                {rule.startTime?.slice(0, 16) ?? '-'} 至 {rule.endTime?.slice(0, 16) ?? '-'}
              </span>
              {rule.reason ? <span>· {rule.reason}</span> : null}
            </div>

            <div className="mt-2.5 flex flex-wrap items-center justify-between gap-3 border-t border-border/60 pt-2.5">
              <div className="flex flex-wrap items-center gap-1">
                {rule.definitionNames.length === 0 ? (
                  <Badge tone="neutral" className="h-5 px-1.5 text-[10px]">
                    适用全部审批流程
                  </Badge>
                ) : (
                  rule.definitionNames.map((name) => (
                    <Badge key={name} tone="neutral" className="h-5 px-1.5 text-[10px] font-normal">
                      {name}
                    </Badge>
                  ))
                )}
              </div>
              <div className="w-36 shrink-0">
                <Progress
                  value={Math.min(100, load * 4)}
                  tone={loadTone}
                  size="xs"
                  label={`代理人待办 ${load} 项`}
                />
              </div>
            </div>
          </div>
        );
      })}
    </div>
  );
}
