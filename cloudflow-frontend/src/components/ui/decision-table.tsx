import * as React from 'react';
import { IconCheck, IconPlayerPlay, IconRoute } from '@tabler/icons-react';
import { Badge } from '@/components/ui/badge';
import { Input } from '@/components/ui/input';
import { cn } from '@/lib/utils';

export interface DecisionRuleColumn {
  key: string;
  label: string;
}

export interface DecisionTableRow {
  id: string;
  gatewayTitle: string;
  edgeLabel: string;
  targetTitle: string;
  priority: number;
  isDefault?: boolean;
  logic: string;
  conditions: Record<string, string>;
  rawExpr?: string;
  evaluate: (inputs: Record<string, string>) => boolean;
}

export interface DecisionTableProps {
  columns: DecisionRuleColumn[];
  rows: DecisionTableRow[];
  onRowClick?: (row: DecisionTableRow) => void;
  className?: string;
}

export function DecisionTable({ columns, rows, onRowClick, className }: DecisionTableProps) {
  const [simInputs, setSimInputs] = React.useState<Record<string, string>>({});

  const matchedIds = React.useMemo(() => {
    const hasAny = Object.values(simInputs).some((v) => v.trim() !== '');
    if (!hasAny) return new Set<string>();
    const matched = new Set<string>();
    const byGateway = new Map<string, DecisionTableRow[]>();
    for (const row of rows) {
      const list = byGateway.get(row.gatewayTitle) ?? [];
      list.push(row);
      byGateway.set(row.gatewayTitle, list);
    }
    byGateway.forEach((group) => {
      const sorted = [...group].sort((a, b) => a.priority - b.priority);
      let hit = false;
      for (const row of sorted) {
        if (!row.isDefault && row.evaluate(simInputs)) {
          matched.add(row.id);
          hit = true;
          break;
        }
      }
      if (!hit) {
        const def = sorted.find((r) => r.isDefault);
        if (def) matched.add(def.id);
      }
    });
    return matched;
  }, [rows, simInputs]);

  if (rows.length === 0) {
    return (
      <div className={cn('rounded-[12px] border border-border bg-card py-14 text-center text-xs text-muted-foreground', className)}>
        当前流程尚未配置条件网关分支，添加排他或包容网关后将自动汇聚为条件决策表
      </div>
    );
  }

  return (
    <div className={cn('flex flex-col gap-3', className)}>
      <div className="rounded-[12px] border border-border bg-card p-3.5">
        <div className="mb-2.5 flex items-center gap-2 text-xs font-semibold text-foreground">
          <IconPlayerPlay className="size-3.5 text-primary" />
          <span>即时条件亮灯演练（输入模拟值实时高亮命中分支）</span>
        </div>
        <div className="grid gap-2.5 sm:grid-cols-2 md:grid-cols-4">
          {columns.map((col) => (
            <div key={col.key} className="space-y-1">
              <label className="text-[11px] text-muted-foreground">{col.label}</label>
              <Input
                value={simInputs[col.key] ?? ''}
                onChange={(e) => setSimInputs((prev) => ({ ...prev, [col.key]: e.target.value }))}
                placeholder={`输入 ${col.label} 测试值…`}
                className="h-8 text-xs"
              />
            </div>
          ))}
        </div>
      </div>

      <div className="overflow-x-auto rounded-[12px] border border-border bg-card">
        <div
          style={{
            gridTemplateColumns: `160px 64px ${columns.map(() => 'minmax(120px, 1fr)').join(' ')} 180px`,
          }}
          className="grid min-w-[680px] border-b border-border bg-muted/40 px-3 py-2 text-[11px] font-semibold text-muted-foreground"
        >
          <div>所属网关 / 分支</div>
          <div>优先级</div>
          {columns.map((col) => (
            <div key={col.key} className="truncate px-1.5">
              {col.label}
            </div>
          ))}
          <div>路由目标节点</div>
        </div>

        <div className="divide-y divide-border">
          {rows.map((row) => {
            const hit = matchedIds.has(row.id);
            return (
              <div
                key={row.id}
                role="button"
                tabIndex={0}
                onClick={() => onRowClick?.(row)}
                onKeyDown={(e) => {
                  if (e.key === 'Enter' || e.key === ' ') onRowClick?.(row);
                }}
                style={{
                  gridTemplateColumns: `160px 64px ${columns.map(() => 'minmax(120px, 1fr)').join(' ')} 180px`,
                }}
                className={cn(
                  'grid min-w-[680px] cursor-pointer items-center px-3 py-2.5 text-xs transition-colors hover:bg-muted/35',
                  hit && 'bg-emerald-500/10 hover:bg-emerald-500/15',
                )}
              >
                <div className="min-w-0 pr-2">
                  <div className="flex items-center gap-1.5 font-medium text-foreground">
                    {hit ? <IconCheck className="size-3.5 shrink-0 text-emerald-600" stroke={2.4} /> : null}
                    <span className="truncate">{row.edgeLabel || '未命名分支'}</span>
                  </div>
                  <div className="truncate text-[11px] text-muted-foreground">{row.gatewayTitle}</div>
                </div>
                <div className="font-mono text-muted-foreground">
                  {row.isDefault ? (
                    <Badge tone="neutral" className="h-5 px-1.5 text-[10px]">
                      默认
                    </Badge>
                  ) : (
                    `P${row.priority}`
                  )}
                </div>
                {columns.map((col) => (
                  <div key={col.key} className="truncate px-1.5 font-mono text-[11px] text-foreground/90">
                    {row.isDefault ? '兜底分支' : row.conditions[col.key] || '—'}
                  </div>
                ))}
                <div className="flex items-center gap-1.5 truncate font-medium text-primary">
                  <IconRoute className="size-3.5 shrink-0" />
                  <span className="truncate">{row.targetTitle}</span>
                </div>
              </div>
            );
          })}
        </div>
      </div>
    </div>
  );
}
