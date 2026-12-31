import * as React from 'react';
import { useMutation } from '@tanstack/react-query';
import { IconCheck, IconLoader2, IconPlayerPlay, IconRefresh, IconX } from '@tabler/icons-react';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Badge } from '@/components/ui/badge';
import { Alert, AlertDescription } from '@/components/ui/alert';
import { UnifiedOrgPicker } from '@/components/patterns/org-picker/UnifiedOrgPicker';
import { flattenFormItems } from '@/components/patterns/workflow';
import { cn } from '@/lib/utils';
import { simulateDesignerGraph } from '@/services/workflow';
import type { FormSchemaDsl, SimulationResultVO, WorkflowGraphDsl } from '@/services/workflow/types';

export interface SimulationDockProps {
  open: boolean;
  onClose: () => void;
  definitionId?: string;
  graph: WorkflowGraphDsl;
  formSchema?: FormSchemaDsl | null;
  activeStepIndex?: number;
  onReplay?: () => void;
  onResult: (result: SimulationResultVO | null) => void;
}

export function SimulationDock({
  open,
  onClose,
  definitionId,
  graph,
  formSchema,
  activeStepIndex = -1,
  onReplay,
  onResult,
}: SimulationDockProps) {
  const flatFields = React.useMemo(() => flattenFormItems(formSchema?.items).slice(0, 8), [formSchema]);
  const [startUserId, setStartUserId] = React.useState<number | undefined>(undefined);
  const [mockData, setMockData] = React.useState<Record<string, string>>({});
  const [result, setResult] = React.useState<SimulationResultVO | null>(null);

  const simMutation = useMutation({
    mutationFn: () => {
      const formData: Record<string, unknown> = {};
      for (const [k, v] of Object.entries(mockData)) {
        if (v === '') continue;
        const num = Number(v);
        formData[k] = Number.isFinite(num) ? num : v;
      }
      return simulateDesignerGraph({
        definitionId,
        graph,
        startUserId,
        formData,
      });
    },
    onSuccess: (res) => {
      setResult(res);
      onResult(res);
    },
  });

  if (!open) return null;

  return (
    <div className="shrink-0 border-t border-border bg-card shadow-lg">
      <div className="flex items-center justify-between border-b border-border bg-muted/30 px-4 py-2">
        <div className="flex items-center gap-2 text-xs font-semibold text-foreground">
          <IconPlayerPlay className="size-3.5 text-primary" />
          <span>纯内存仿真试跑控制台（零数据库落库）</span>
          {result ? (
            <Badge
              tone="neutral"
              className={
                result.passed
                  ? 'h-5 bg-emerald-500/12 text-[10px] text-emerald-700'
                  : 'h-5 bg-amber-500/12 text-[10px] text-amber-700'
              }
            >
              终态：{result.endStatus} · 经过 {result.steps.length} 步
            </Badge>
          ) : null}
        </div>
        <div className="flex items-center gap-2">
          {result && onReplay ? (
            <Button
              type="button"
              variant="outline"
              size="sm"
              className="h-7 px-2.5 text-xs"
              onClick={onReplay}
            >
              <IconRefresh className="mr-1 size-3.5" />
              重播流光
            </Button>
          ) : null}
          <Button
            type="button"
            size="sm"
            className="h-7 px-3 text-xs"
            disabled={simMutation.isPending}
            onClick={() => simMutation.mutate()}
          >
            {simMutation.isPending ? (
              <IconLoader2 className="mr-1.5 size-3.5 animate-spin" />
            ) : (
              <IconPlayerPlay className="mr-1.5 size-3.5" />
            )}
            执行仿真试跑
          </Button>
          <Button
            type="button"
            variant="ghost"
            size="icon"
            className="size-7"
            onClick={() => {
              setResult(null);
              onResult(null);
              onClose();
            }}
          >
            <IconX className="size-4" />
          </Button>
        </div>
      </div>

      <div className="grid max-h-[240px] grid-cols-1 overflow-y-auto lg:grid-cols-[360px_1fr]">
        <div className="space-y-2.5 border-b border-border p-3.5 lg:border-b-0 lg:border-r">
          <div className="space-y-1">
            <label className="text-[11px] font-medium text-muted-foreground">模拟发起人（留空为当前用户）</label>
            <UnifiedOrgPicker
              mode="user"
              multiple={false}
              value={startUserId}
              placeholder="选择模拟发起人…"
              onChange={(v) => setStartUserId(typeof v === 'number' ? v : undefined)}
            />
          </div>
          <div className="grid grid-cols-2 gap-2">
            {flatFields.map((f) => (
              <div key={f.id} className="space-y-0.5">
                <label className="truncate text-[11px] text-muted-foreground">{f.label}</label>
                <Input
                  value={mockData[f.id] ?? ''}
                  onChange={(e) => setMockData((p) => ({ ...p, [f.id]: e.target.value }))}
                  placeholder={f.id}
                  className="h-7 text-xs"
                />
              </div>
            ))}
          </div>
        </div>

        <div className="space-y-2 p-3.5">
          {!result ? (
            <div className="py-8 text-center text-xs text-muted-foreground">
              填写上方模拟表单数值后点击「执行仿真试跑」，画布将沿命中路径逐节点播放流光并点亮审批轨迹
            </div>
          ) : (
            <>
              {result.warnings.length > 0 ? (
                <Alert variant="warning">
                  <AlertDescription>{result.warnings.join('；')}</AlertDescription>
                </Alert>
              ) : null}
              <div className="space-y-1.5">
                {result.steps.map((s, idx) => {
                  const isActive = activeStepIndex >= 0 && idx === activeStepIndex;
                  const isDone = activeStepIndex < 0 || idx < activeStepIndex;
                  return (
                    <div
                      key={s.stepOrder}
                      className={cn(
                        'wf-flb-tag flex flex-wrap items-center justify-between gap-2 rounded-[8px] border px-3 py-1.5 text-xs transition-colors',
                        isActive
                          ? 'border-primary bg-primary/8 shadow-xs'
                          : isDone
                            ? 'border-success/35 bg-success/5'
                            : 'border-border bg-muted/20 opacity-60',
                      )}
                    >
                      <div className="flex items-center gap-2">
                        {isActive ? (
                          <span className="size-2 animate-pulse rounded-full bg-primary" />
                        ) : isDone ? (
                          <span className="flex size-4 items-center justify-center rounded-full bg-success/15 text-success">
                            <IconCheck className="size-2.5" stroke={2.6} />
                          </span>
                        ) : (
                          <span className="font-mono text-[11px] text-muted-foreground">#{s.stepOrder}</span>
                        )}
                        <span className="font-medium text-foreground">{s.nodeName}</span>
                        <Badge tone="neutral" className="h-4 px-1 text-[10px]">
                          {s.outcome}
                        </Badge>
                      </div>
                      <div className="text-[11px] text-muted-foreground">
                        {s.assigneeNames.length > 0 ? `处理人：${s.assigneeNames.join('、')}` : s.detail || '-'}
                      </div>
                    </div>
                  );
                })}
              </div>
            </>
          )}
        </div>
      </div>
    </div>
  );
}
