import * as React from 'react';
import {
  IconBell,
  IconBolt,
  IconCheck,
  IconChecklist,
  IconClock,
  IconCode,
  IconFlag,
  IconGitFork,
  IconMailForward,
  IconPlayerPlay,
  IconPlus,
  IconSubtask,
  IconTrash,
  IconUserCheck,
  IconWorld,
} from '@tabler/icons-react';
import { Badge } from '@/components/ui/badge';
import { Button } from '@/components/ui/button';
import { Popover, PopoverContent, PopoverTrigger } from '@/components/ui/popover';
import { cn } from '@/lib/utils';
import type { WorkflowEdgeDef, WorkflowGraphDsl, WorkflowNodeDef, WorkflowNodeType } from '@/services/workflow/types';
import { NODE_META_MAP, NODE_TYPE_METAS } from './designerUtils';

export type CanvasSimNodeState = 'idle' | 'running' | 'done' | 'skipped';

export interface SimpleFlowCanvasProps {
  graph: WorkflowGraphDsl;
  selectedNodeId?: string | null;
  selectedEdgeId?: string | null;
  highlightedNodeIds?: string[];
  highlightedEdgeIds?: string[];
  activeNodeId?: string | null;
  activeEdgeId?: string | null;
  hasSimulationResult?: boolean;
  readOnly?: boolean;
  onSelectNode?: (nodeId: string) => void;
  onSelectEdge?: (edgeId: string) => void;
  onInsertOnEdge?: (edgeId: string, type: WorkflowNodeType) => void;
  onDeleteNode?: (nodeId: string) => void;
  onAddGatewayBranch?: (gatewayId: string) => void;
}

export function renderNodeIcon(type: WorkflowNodeType) {
  const cls = 'size-4 shrink-0';
  switch (type) {
    case 'START':
      return <IconPlayerPlay className={cls} />;
    case 'APPROVAL':
      return <IconUserCheck className={cls} />;
    case 'HANDLING':
      return <IconChecklist className={cls} />;
    case 'CC':
      return <IconMailForward className={cls} />;
    case 'EXCLUSIVE_GATEWAY':
    case 'PARALLEL_GATEWAY':
    case 'INCLUSIVE_GATEWAY':
      return <IconGitFork className={cls} />;
    case 'TIMER':
      return <IconClock className={cls} />;
    case 'HTTP_TRIGGER':
      return <IconWorld className={cls} />;
    case 'SCRIPT':
      return <IconCode className={cls} />;
    case 'SUB_PROCESS':
      return <IconSubtask className={cls} />;
    case 'NOTIFICATION':
      return <IconBell className={cls} />;
    case 'END':
      return <IconFlag className={cls} />;
    default:
      return <IconBolt className={cls} />;
  }
}

export function summarizeWorkflowNode(node: WorkflowNodeDef): string {
  const cfg = node.config ?? {};
  switch (node.type) {
    case 'START':
      return '发起人提交表单后启动流程';
    case 'APPROVAL':
      return `${cfg.approverSource || 'DEPT_MANAGER'} · ${cfg.signMode || 'SINGLE'}`;
    case 'HANDLING':
      return `经办办理 · ${cfg.handlerSource || 'SPECIFIED_USERS'}`;
    case 'CC':
      return `抄送 · ${cfg.approverSource || 'SPECIFIED_USERS'}`;
    case 'EXCLUSIVE_GATEWAY':
      return '按分支优先级命中首个满足条件';
    case 'PARALLEL_GATEWAY':
      return '同时并行执行全部子分支';
    case 'INCLUSIVE_GATEWAY':
      return '同时执行所有命中条件的分支';
    case 'TIMER':
      return `等待 ${cfg.delayMinutes ?? 60} 分钟 (${cfg.timerMode ?? 'RELATIVE'})`;
    case 'HTTP_TRIGGER':
      return `${cfg.httpMethod ?? 'POST'} ${cfg.httpUrl || '未配置 URL'}`;
    case 'SCRIPT':
      return `Groovy 沙箱 → ${cfg.outputVariable || 'result'}`;
    case 'SUB_PROCESS':
      return cfg.subProcessKey ? `子流程 ${cfg.subProcessKey}` : '未选择子流程';
    case 'NOTIFICATION':
      return `通道：${(cfg.channels ?? ['IN_APP']).join(', ')}`;
    case 'END':
      return '写入终态并触发业务 Outbox 回调';
    default:
      return '';
  }
}

const INSERTABLE_TYPES = NODE_TYPE_METAS.filter((m) => m.type !== 'START' && m.type !== 'END');

export function SimpleFlowCanvas({
  graph,
  selectedNodeId,
  selectedEdgeId,
  highlightedNodeIds = [],
  highlightedEdgeIds = [],
  activeNodeId = null,
  activeEdgeId = null,
  hasSimulationResult = false,
  readOnly = false,
  onSelectNode,
  onSelectEdge,
  onInsertOnEdge,
  onDeleteNode,
  onAddGatewayBranch,
}: SimpleFlowCanvasProps) {
  const highlightSet = React.useMemo(() => new Set(highlightedNodeIds), [highlightedNodeIds]);
  const highlightEdgeSet = React.useMemo(() => new Set(highlightedEdgeIds), [highlightedEdgeIds]);
  const nodeMap = React.useMemo(() => new Map(graph.nodes.map((n) => [n.id, n])), [graph.nodes]);
  const outEdgeMap = React.useMemo(() => {
    const map = new Map<string, WorkflowEdgeDef[]>();
    for (const e of graph.edges) {
      const list = map.get(e.source) ?? [];
      list.push(e);
      map.set(e.source, list);
    }
    map.forEach((arr) => arr.sort((a, b) => (a.priority ?? 1) - (b.priority ?? 1)));
    return map;
  }, [graph.edges]);

  const startNode = graph.nodes.find((n) => n.type === 'START') ?? graph.nodes[0];

  const resolveSimState = (nodeId: string): CanvasSimNodeState => {
    if (activeNodeId === nodeId) return 'running';
    if (highlightSet.has(nodeId)) return 'done';
    if (hasSimulationResult) return 'skipped';
    return 'idle';
  };

  const resolveEdgeFlow = (edge: WorkflowEdgeDef): 'running' | 'done' | 'idle' => {
    if (activeEdgeId === edge.id) return 'running';
    if (highlightEdgeSet.has(edge.id)) return 'done';
    if (highlightSet.has(edge.source) && (highlightSet.has(edge.target) || activeNodeId === edge.target)) {
      return activeNodeId === edge.target ? 'running' : 'done';
    }
    return 'idle';
  };

  const renderInsertButton = (edge: WorkflowEdgeDef) => {
    const flow = resolveEdgeFlow(edge);
    if (readOnly || !onInsertOnEdge) {
      return <div className="wf-flb-link h-8" data-flow={flow} />;
    }
    return (
      <div className="flex flex-col items-center">
        <div className="wf-flb-link h-4" data-flow={flow} />
        <Popover>
          <PopoverTrigger
            type="button"
            title="在此插入节点"
            className={cn(
              'flex size-6 items-center justify-center rounded-full border bg-card text-muted-foreground shadow-xs transition-all duration-150 hover:scale-115 hover:border-primary hover:bg-primary hover:text-primary-foreground active:scale-95',
              flow === 'running'
                ? 'border-primary text-primary ring-2 ring-primary/20'
                : flow === 'done'
                  ? 'border-success/60 text-success'
                  : 'border-border',
            )}
          >
            <IconPlus className="size-3.5" stroke={2.2} />
          </PopoverTrigger>
          <PopoverContent className="wf-flb-tag w-[264px] p-2">
            <div className="mb-1.5 px-1.5 text-[11px] font-semibold text-muted-foreground">选择插入的节点类型</div>
            <div className="grid grid-cols-2 gap-1">
              {INSERTABLE_TYPES.map((m) => (
                <button
                  key={m.type}
                  type="button"
                  onClick={() => onInsertOnEdge(edge.id, m.type)}
                  className="flex items-center gap-1.5 rounded-[7px] px-2 py-1.5 text-left text-xs text-foreground transition-colors hover:bg-muted"
                >
                  {renderNodeIcon(m.type)}
                  <span className="truncate">{m.label}</span>
                </button>
              ))}
            </div>
          </PopoverContent>
        </Popover>
        <div className="wf-flb-link h-4" data-flow={flow} />
      </div>
    );
  };

  let renderOrder = 0;

  const renderChain = (nodeId: string, stopAtId: string | null, seen: Set<string>): React.ReactNode => {
    if (!nodeId || nodeId === stopAtId || seen.has(nodeId)) return null;
    const node = nodeMap.get(nodeId);
    if (!node) return null;
    const nextSeen = new Set(seen);
    nextSeen.add(nodeId);
    const stepIndex = renderOrder++;

    const meta = NODE_META_MAP[node.type];
    const outs = outEdgeMap.get(nodeId) ?? [];
    const selected = selectedNodeId === node.id;
    const simState = resolveSimState(node.id);
    const isGateway =
      node.type === 'EXCLUSIVE_GATEWAY' ||
      node.type === 'PARALLEL_GATEWAY' ||
      node.type === 'INCLUSIVE_GATEWAY';

    let joinId: string | null = null;
    if (isGateway && outs.length > 1) {
      const targetCounts = new Map<string, number>();
      const walkCollect = (curr: string, depth: number, localVisited: Set<string>) => {
        if (depth > 15 || localVisited.has(curr)) return;
        localVisited.add(curr);
        targetCounts.set(curr, (targetCounts.get(curr) ?? 0) + 1);
        for (const e of outEdgeMap.get(curr) ?? []) {
          walkCollect(e.target, depth + 1, localVisited);
        }
      };
      for (const branchEdge of outs) {
        walkCollect(branchEdge.target, 0, new Set<string>());
      }
      for (const [candidate, count] of targetCounts.entries()) {
        if (count >= outs.length) {
          joinId = candidate;
          break;
        }
      }
    }

    const stepStyle = { '--wf-i': Math.min(stepIndex, 10) } as React.CSSProperties;

    return (
      <div key={node.id} className="wf-flb-step flex flex-col items-center" style={stepStyle}>
        <div
          role="button"
          tabIndex={0}
          data-sim-state={simState}
          data-selected={selected ? 'true' : undefined}
          onClick={() => onSelectNode?.(node.id)}
          onKeyDown={(e) => {
            if (e.key === 'Enter' || e.key === ' ') onSelectNode?.(node.id);
          }}
          className={cn(
            'wf-flb-card group relative w-[264px] cursor-pointer rounded-[12px] border bg-card p-3 text-left shadow-xs',
            selected ? 'border-primary ring-2 ring-primary/20' : 'border-border hover:border-primary/40',
          )}
        >
          <div className="flex items-center justify-between gap-2">
            <div className="flex min-w-0 items-center gap-2">
              <span className={cn('flex size-7 shrink-0 items-center justify-center rounded-[8px] border', meta.toneClass)}>
                {renderNodeIcon(node.type)}
              </span>
              <div className="min-w-0">
                <div className="truncate text-[13px] font-semibold text-foreground">{node.title}</div>
                <div className="font-mono text-[10px] text-muted-foreground">{meta.label}</div>
              </div>
            </div>
            <div className="flex shrink-0 items-center gap-1">
              {simState === 'done' ? (
                <span
                  className="wf-pro-done-badge flex size-5 items-center justify-center rounded-full bg-success/15 text-success"
                  title="仿真已通过"
                >
                  <IconCheck className="size-3" stroke={2.6} />
                </span>
              ) : simState === 'running' ? (
                <span className="inline-flex items-center gap-1 rounded-full bg-primary/12 px-1.5 py-0.5 text-[10px] font-medium text-primary">
                  <span className="size-1.5 animate-pulse rounded-full bg-primary" />
                  执行中
                </span>
              ) : null}
              {!readOnly && node.type !== 'START' && node.type !== 'END' && onDeleteNode ? (
                <Button
                  type="button"
                  variant="ghost"
                  size="icon"
                  className="size-6 opacity-0 transition-opacity hover:text-destructive group-hover:opacity-100"
                  onClick={(e) => {
                    e.stopPropagation();
                    onDeleteNode(node.id);
                  }}
                >
                  <IconTrash className="size-3.5" />
                </Button>
              ) : null}
            </div>
          </div>

          <div className="mt-2 truncate rounded-[6px] bg-muted/40 px-2 py-1 text-[11px] text-muted-foreground">
            {summarizeWorkflowNode(node)}
          </div>

          {simState === 'running' || simState === 'done' ? (
            <div className="wf-flb-meter mt-2" data-tone={simState}>
              <i />
            </div>
          ) : null}
        </div>

        {isGateway && outs.length > 0 ? (
          <div className="flex flex-col items-center">
            <div
              className="wf-flb-link h-4"
              data-flow={simState === 'done' ? 'done' : simState === 'running' ? 'running' : 'idle'}
            />
            {!readOnly && onAddGatewayBranch ? (
              <Button
                type="button"
                variant="outline"
                size="sm"
                className="mb-2 h-6 px-2 text-[11px]"
                onClick={() => onAddGatewayBranch(node.id)}
              >
                <IconPlus className="mr-1 size-3" />
                新增条件分支
              </Button>
            ) : null}
            <div className="relative flex items-start gap-6 rounded-[14px] border border-dashed border-border/80 bg-muted/15 px-5 py-4">
              {outs.map((branchEdge) => {
                const edgeSelected = selectedEdgeId === branchEdge.id;
                const edgeFlow = resolveEdgeFlow(branchEdge);
                const ruleCount = branchEdge.conditionGroup?.rules?.length ?? 0;
                return (
                  <div key={branchEdge.id} className="flex flex-col items-center">
                    <button
                      type="button"
                      onClick={() => onSelectEdge?.(branchEdge.id)}
                      className={cn(
                        'wf-flb-tag mb-1 flex items-center gap-1.5 rounded-full border px-2.5 py-1 text-[11px] font-medium transition-all',
                        edgeSelected
                          ? 'border-primary bg-primary/10 text-primary shadow-xs'
                          : edgeFlow === 'running'
                            ? 'border-primary bg-primary/12 text-primary'
                            : edgeFlow === 'done'
                              ? 'border-success/60 bg-success/10 text-success'
                              : 'border-border bg-card text-foreground hover:border-primary/40',
                      )}
                    >
                      <span>{branchEdge.label || (branchEdge.isDefault ? '默认分支' : '条件分支')}</span>
                      {branchEdge.isDefault ? (
                        <Badge tone="neutral" className="h-4 px-1 text-[9px]">兜底</Badge>
                      ) : ruleCount > 0 ? (
                        <Badge tone="neutral" className="h-4 px-1 text-[9px]">{ruleCount}条</Badge>
                      ) : null}
                    </button>
                    {renderInsertButton(branchEdge)}
                    {renderChain(branchEdge.target, joinId, nextSeen)}
                  </div>
                );
              })}
            </div>
            {joinId ? (
              <>
                <div
                  className="wf-flb-link h-5"
                  data-flow={
                    activeNodeId === joinId
                      ? 'running'
                      : highlightSet.has(joinId)
                        ? 'done'
                        : 'idle'
                  }
                />
                {renderChain(joinId, stopAtId, nextSeen)}
              </>
            ) : null}
          </div>
        ) : outs.length === 1 ? (
          <>
            {renderInsertButton(outs[0])}
            {renderChain(outs[0].target, stopAtId, nextSeen)}
          </>
        ) : null}
      </div>
    );
  };

  if (!startNode) {
    return (
      <div className="flex flex-1 items-center justify-center p-10 text-xs text-muted-foreground">
        暂无流程节点
      </div>
    );
  }

  return (
    <div className="flex min-h-full w-full flex-col items-center overflow-auto bg-muted/20 px-6 py-8">
      {renderChain(startNode.id, null, new Set<string>())}
    </div>
  );
}
