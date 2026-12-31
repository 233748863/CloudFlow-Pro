import * as React from 'react';
import {
  applyNodeChanges,
  Background,
  Controls,
  EdgeLabelRenderer,
  getSmoothStepPath,
  Handle,
  MarkerType,
  MiniMap,
  Panel,
  Position,
  ReactFlow,
  ReactFlowProvider,
  useReactFlow,
  type Connection,
  type ConnectionLineComponentProps,
  type Edge,
  type EdgeProps,
  type Node,
  type NodeChange,
  type NodeProps,
} from '@xyflow/react';
import '@xyflow/react/dist/style.css';
import { IconCheck, IconFocusCentered, IconLayoutAlignTop, IconSparkles, IconTrash } from '@tabler/icons-react';
import { Button } from '@/components/ui/button';
import { cn } from '@/lib/utils';
import type { WorkflowGraphDsl, WorkflowNodeDef, WorkflowNodeType } from '@/services/workflow/types';
import { NODE_META_MAP, genId } from './designerUtils';
import { renderNodeIcon, summarizeWorkflowNode, type CanvasSimNodeState } from './SimpleFlowCanvas';

export const PALETTE_NODE_MIME = 'application/x-cloudflow-node-type';

interface RfNodeData extends Record<string, unknown> {
  nodeDef: WorkflowNodeDef;
  simState: CanvasSimNodeState;
  justArrived: boolean;
  readOnly: boolean;
  onDelete?: (nodeId: string) => void;
}

interface RfEdgeData extends Record<string, unknown> {
  labelText?: string;
  isDefault?: boolean;
  ruleCount: number;
  flowState: 'idle' | 'running' | 'done';
  onSelect?: (edgeId: string) => void;
}

function WorkflowCardNode({ data, selected, dragging }: NodeProps<Node<RfNodeData>>) {
  const def = data.nodeDef;
  const meta = NODE_META_MAP[def.type];
  const simState = data.simState;

  return (
    <div className="wf-pro-node-enter relative pt-4">
      <span
        className={cn(
          'pointer-events-none absolute left-1 top-0 inline-flex items-center rounded-[5px] border px-1.5 py-0.5 font-mono text-[9.5px] font-medium tracking-wide',
          selected
            ? 'border-primary/40 bg-primary/10 text-primary'
            : simState === 'running'
              ? 'border-primary/50 bg-primary/12 text-primary'
              : simState === 'done'
                ? 'border-success/45 bg-success/12 text-success'
                : 'border-border/80 bg-card/95 text-muted-foreground',
        )}
      >
        {meta.label}
      </span>

      <div
        data-dragging={dragging ? 'true' : undefined}
        data-sim-state={simState}
        className={cn(
          'wf-pro-card group relative w-[240px] cursor-grab rounded-[12px] border bg-card p-3 text-left shadow-xs active:cursor-grabbing',
          selected ? 'border-primary ring-2 ring-primary/25' : 'border-border hover:border-primary/45',
        )}
      >
        {def.type !== 'START' ? (
          <Handle
            type="target"
            position={Position.Top}
            data-arrived={data.justArrived ? 'true' : undefined}
            className="wf-pro-handle !size-2.5 !border-2 !border-card !bg-primary"
          />
        ) : null}

        <div className="flex items-center justify-between gap-2">
          <div className="flex min-w-0 items-center gap-2">
            <span className={cn('flex size-7 shrink-0 items-center justify-center rounded-[8px] border', meta.toneClass)}>
              {renderNodeIcon(def.type)}
            </span>
            <div className="min-w-0 flex-1">
              <div className="truncate text-[12.5px] font-semibold text-foreground">{def.title}</div>
              <div className="truncate text-[10.5px] text-muted-foreground">{summarizeWorkflowNode(def)}</div>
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
              <span className="size-2 animate-pulse rounded-full bg-primary" title="当前执行节点" />
            ) : null}

            {!data.readOnly && def.type !== 'START' && def.type !== 'END' && data.onDelete ? (
              <button
                type="button"
                title="删除节点"
                className="flex size-5 items-center justify-center rounded text-muted-foreground opacity-0 transition-opacity hover:bg-destructive/10 hover:text-destructive group-hover:opacity-100"
                onClick={(e) => {
                  e.stopPropagation();
                  data.onDelete?.(def.id);
                }}
              >
                <IconTrash className="size-3" />
              </button>
            ) : null}
          </div>
        </div>

        {simState === 'running' || simState === 'done' ? (
          <div className="wf-flb-meter mt-2.5" data-tone={simState}>
            <i />
          </div>
        ) : null}

        {def.type !== 'END' ? (
          <Handle
            type="source"
            position={Position.Bottom}
            className="wf-pro-handle !size-2.5 !border-2 !border-card !bg-primary"
          />
        ) : null}
      </div>
    </div>
  );
}

function AnimatedWorkflowEdge({
  id,
  sourceX,
  sourceY,
  targetX,
  targetY,
  sourcePosition,
  targetPosition,
  selected,
  markerEnd,
  data,
}: EdgeProps<Edge<RfEdgeData>>) {
  const [hovered, setHovered] = React.useState(false);
  const [edgePath, labelX, labelY] = getSmoothStepPath({
    sourceX,
    sourceY,
    sourcePosition,
    targetX,
    targetY,
    targetPosition,
    borderRadius: 16,
  });

  const flowState = data?.flowState ?? 'idle';
  const showTrace = flowState === 'running' || flowState === 'done' || Boolean(selected) || hovered;
  const traceColor =
    flowState === 'done' ? 'var(--success)' : 'var(--primary)';

  return (
    <g
      onMouseEnter={() => setHovered(true)}
      onMouseLeave={() => setHovered(false)}
      className="cursor-pointer"
    >
      {/* 宽透明热区，确保连线容易悬停与点击 */}
      <path d={edgePath} fill="none" stroke="transparent" strokeWidth={16} />

      {/* 基础轨迹线 */}
      <path
        d={edgePath}
        fill="none"
        markerEnd={markerEnd}
        style={{
          stroke:
            flowState === 'done'
              ? 'color-mix(in srgb, var(--success) 55%, var(--aui-border-strong))'
              : flowState === 'running' || selected
                ? 'color-mix(in srgb, var(--primary) 55%, var(--aui-border-strong))'
                : hovered
                  ? 'var(--primary)'
                  : 'var(--aui-border-strong)',
          strokeWidth: showTrace ? 2 : 1.5,
          transition: 'stroke 160ms ease, stroke-width 160ms ease',
        }}
      />

      {/* 绘线高光层（仿 workflow-builder ui-wf-edge--lit） */}
      {flowState === 'running' || flowState === 'done' ? (
        <path
          d={edgePath}
          pathLength={1}
          fill="none"
          className="wf-pro-edge-lit"
          style={{
            stroke: traceColor,
            strokeWidth: flowState === 'running' ? 2.2 : 1.8,
          }}
        />
      ) : null}

      {/* 三层流光彗星束（仿 workflow-builder ui-wf-trace1/2/3） */}
      {showTrace ? (
        <>
          <path
            d={edgePath}
            pathLength={1}
            fill="none"
            className="wf-pro-trace-1"
            style={{
              stroke: traceColor,
              strokeWidth: flowState === 'running' ? 4.5 : 3.2,
              opacity: 0.25,
            }}
          />
          <path
            d={edgePath}
            pathLength={1}
            fill="none"
            className="wf-pro-trace-2"
            style={{
              stroke: traceColor,
              strokeWidth: flowState === 'running' ? 2.8 : 2.1,
              opacity: 0.65,
            }}
          />
          <path
            d={edgePath}
            pathLength={1}
            fill="none"
            className="wf-pro-trace-3"
            style={{
              stroke: traceColor,
              strokeWidth: flowState === 'running' ? 2 : 1.5,
            }}
          />
        </>
      ) : null}

      {data?.labelText ? (
        <EdgeLabelRenderer>
          <div
            style={{
              position: 'absolute',
              transform: `translate(-50%, -50%) translate(${labelX}px, ${labelY}px)`,
              pointerEvents: 'all',
            }}
            className="nodrag nopan"
          >
            <button
              type="button"
              onClick={(e) => {
                e.stopPropagation();
                data.onSelect?.(id);
              }}
              className={cn(
                'wf-flb-tag inline-flex items-center gap-1 rounded-full border px-2 py-0.5 text-[10.5px] font-medium shadow-xs transition-colors',
                selected
                  ? 'border-primary bg-primary/12 text-primary'
                  : flowState === 'done'
                    ? 'border-success/55 bg-card text-success'
                    : flowState === 'running'
                      ? 'border-primary/60 bg-card text-primary'
                      : 'border-border bg-card/95 text-foreground hover:border-primary/45',
              )}
            >
              <span>{data.labelText}</span>
              {data.ruleCount > 0 ? (
                <span className="rounded bg-muted px-1 font-mono text-[9px] text-muted-foreground">
                  {data.ruleCount}
                </span>
              ) : null}
            </button>
          </div>
        </EdgeLabelRenderer>
      ) : null}
    </g>
  );
}

function AnimatedConnectionLine({
  fromX,
  fromY,
  toX,
  toY,
  fromPosition,
  toPosition,
}: ConnectionLineComponentProps) {
  const [path] = getSmoothStepPath({
    sourceX: fromX,
    sourceY: fromY,
    sourcePosition: fromPosition,
    targetX: toX,
    targetY: toY,
    targetPosition: toPosition,
    borderRadius: 16,
  });

  return (
    <g>
      <path d={path} fill="none" className="wf-pro-edge-draft" />
      <circle
        cx={toX}
        cy={toY}
        r={4.5}
        style={{
          fill: 'var(--card)',
          stroke: 'var(--primary)',
          strokeWidth: 2,
        }}
      />
    </g>
  );
}

const NODE_TYPES = { wfCard: WorkflowCardNode };
const EDGE_TYPES = { wfAnimated: AnimatedWorkflowEdge };

export interface ProXyFlowCanvasProps {
  graph: WorkflowGraphDsl;
  selectedNodeId?: string | null;
  selectedEdgeId?: string | null;
  highlightedNodeIds?: string[];
  highlightedEdgeIds?: string[];
  activeNodeId?: string | null;
  activeEdgeId?: string | null;
  hasSimulationResult?: boolean;
  readOnly?: boolean;
  onChange: (next: WorkflowGraphDsl) => void;
  onSelectNode: (nodeId: string | null) => void;
  onSelectEdge: (edgeId: string | null) => void;
  onDropNewNode?: (type: WorkflowNodeType, position: { x: number; y: number }) => void;
  onDeleteNode?: (nodeId: string) => void;
  onAutoLayout?: () => void;
}

function ProXyFlowCanvasInner({
  graph,
  selectedNodeId,
  selectedEdgeId,
  highlightedNodeIds = [],
  highlightedEdgeIds = [],
  activeNodeId = null,
  activeEdgeId = null,
  hasSimulationResult = false,
  readOnly = false,
  onChange,
  onSelectNode,
  onSelectEdge,
  onDropNewNode,
  onDeleteNode,
  onAutoLayout,
}: ProXyFlowCanvasProps) {
  const { screenToFlowPosition, fitView } = useReactFlow();
  const [dragOver, setDragOver] = React.useState(false);

  const hlNodesKey = highlightedNodeIds.join(',');
  const hlEdgesKey = highlightedEdgeIds.join(',');

  const buildNodes = React.useCallback(
    (prev: Node<RfNodeData>[]): Node<RfNodeData>[] => {
      const hlNodes = new Set(highlightedNodeIds);
      const prevById = new Map(prev.map((item) => [item.id, item]));
      return graph.nodes.map((n) => {
        const existing = prevById.get(n.id);
        const pos = existing?.dragging ? existing.position : (n.position ?? existing?.position ?? { x: 360, y: 120 });
        const simState: CanvasSimNodeState =
          activeNodeId === n.id
            ? 'running'
            : hlNodes.has(n.id)
              ? 'done'
              : hasSimulationResult
                ? 'skipped'
                : 'idle';
        return {
          ...(existing ?? {}),
          id: n.id,
          type: 'wfCard',
          position: pos,
          selected: n.id === selectedNodeId,
          data: {
            nodeDef: n,
            simState,
            justArrived: activeNodeId === n.id,
            readOnly,
            onDelete: onDeleteNode,
          },
        };
      });
    },
    // eslint-disable-next-line react-hooks/exhaustive-deps
    [graph.nodes, hlNodesKey, activeNodeId, hasSimulationResult, selectedNodeId, readOnly, onDeleteNode],
  );

  const [rfNodes, setRfNodes] = React.useState<Node<RfNodeData>[]>(() => buildNodes([]));

  React.useEffect(() => {
    setRfNodes((prev) => buildNodes(prev));
  }, [buildNodes]);

  const handleNodesChange = React.useCallback(
    (changes: NodeChange<Node<RfNodeData>>[]) => {
      const safeChanges = changes.filter((c) => c.type !== 'remove');
      if (safeChanges.length > 0) {
        setRfNodes((prev) => applyNodeChanges(safeChanges, prev));
      }
    },
    [],
  );

  const handleSelectEdge = React.useCallback(
    (edgeId: string) => {
      onSelectNode(null);
      onSelectEdge(edgeId);
    },
    [onSelectEdge, onSelectNode],
  );

  const rfEdges: Edge<RfEdgeData>[] = React.useMemo(() => {
    const hlEdges = new Set(highlightedEdgeIds);
    const hlNodes = new Set(highlightedNodeIds);
    return graph.edges.map((e) => {
      const flowState: 'idle' | 'running' | 'done' =
        activeEdgeId === e.id
          ? 'running'
          : hlEdges.has(e.id) || (hlNodes.has(e.source) && hlNodes.has(e.target))
            ? 'done'
            : hlNodes.has(e.source) && activeNodeId === e.target
              ? 'running'
              : 'idle';
      const labelText = e.label || (e.isDefault ? '默认' : undefined);
      return {
        id: e.id,
        source: e.source,
        target: e.target,
        selected: e.id === selectedEdgeId,
        type: 'wfAnimated',
        markerEnd: {
          type: MarkerType.ArrowClosed,
          color:
            flowState === 'done'
              ? 'var(--success)'
              : flowState === 'running' || e.id === selectedEdgeId
                ? 'var(--primary)'
                : 'var(--aui-border-strong)',
        },
        data: {
          labelText,
          isDefault: e.isDefault,
          ruleCount: e.conditionGroup?.rules?.length ?? 0,
          flowState,
          onSelect: handleSelectEdge,
        },
      };
    });
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [graph.edges, hlEdgesKey, hlNodesKey, activeEdgeId, activeNodeId, selectedEdgeId, handleSelectEdge]);

  const handleConnect = (conn: Connection) => {
    if (readOnly || !conn.source || !conn.target) return;
    if (conn.source === conn.target) return;
    const exists = graph.edges.some((e) => e.source === conn.source && e.target === conn.target);
    if (exists) return;
    onChange({
      ...graph,
      edges: [
        ...graph.edges,
        {
          id: genId('edge'),
          source: conn.source,
          target: conn.target,
          priority: 1,
        },
      ],
    });
  };

  const handleDragOver = (e: React.DragEvent<HTMLDivElement>) => {
    if (readOnly || !onDropNewNode) return;
    if (!e.dataTransfer.types.includes(PALETTE_NODE_MIME)) return;
    e.preventDefault();
    e.dataTransfer.dropEffect = 'copy';
    if (!dragOver) setDragOver(true);
  };

  const handleDragLeave = (e: React.DragEvent<HTMLDivElement>) => {
    if (!e.currentTarget.contains(e.relatedTarget as globalThis.Node | null)) {
      setDragOver(false);
    }
  };

  const handleDrop = (e: React.DragEvent<HTMLDivElement>) => {
    e.preventDefault();
    setDragOver(false);
    if (readOnly || !onDropNewNode) return;
    const rawType = e.dataTransfer.getData(PALETTE_NODE_MIME) as WorkflowNodeType;
    if (!rawType || !(rawType in NODE_META_MAP)) return;
    const flowPos = screenToFlowPosition({ x: e.clientX, y: e.clientY });
    onDropNewNode(rawType, {
      x: Math.round(flowPos.x - 120),
      y: Math.round(flowPos.y - 36),
    });
  };

  return (
    <div
      className="wf-pro-dropzone h-full min-h-[520px] w-full bg-muted/15"
      data-drag-over={dragOver ? 'true' : undefined}
      onDragOver={handleDragOver}
      onDragLeave={handleDragLeave}
      onDrop={handleDrop}
    >
      {dragOver ? (
        <div className="wf-flb-tag pointer-events-none absolute left-1/2 top-4 z-20 flex -translate-x-1/2 items-center gap-1.5 rounded-full border border-primary/40 bg-card/95 px-3 py-1 text-xs font-medium text-primary shadow-sm backdrop-blur-xs">
          <IconSparkles className="size-3.5" />
          <span>松手将节点放置到画布此处</span>
        </div>
      ) : null}

      <ReactFlow
        nodes={rfNodes}
        edges={rfEdges}
        nodeTypes={NODE_TYPES}
        edgeTypes={EDGE_TYPES}
        connectionLineComponent={AnimatedConnectionLine}
        fitView
        nodesDraggable={!readOnly}
        nodesConnectable={!readOnly}
        onNodesChange={handleNodesChange}
        onConnect={handleConnect}
        onNodeClick={(_, node) => {
          onSelectEdge(null);
          onSelectNode(node.id);
        }}
        onEdgeClick={(_, edge) => {
          onSelectNode(null);
          onSelectEdge(edge.id);
        }}
        onPaneClick={() => {
          onSelectNode(null);
          onSelectEdge(null);
        }}
        onNodeDragStop={(_, node) => {
          if (readOnly) return;
          onChange({
            ...graph,
            nodes: graph.nodes.map((n) =>
              n.id === node.id ? { ...n, position: { x: Math.round(node.position.x), y: Math.round(node.position.y) } } : n,
            ),
          });
        }}
        onEdgesDelete={(deleted) => {
          if (readOnly) return;
          const delSet = new Set(deleted.map((d) => d.id));
          onChange({ ...graph, edges: graph.edges.filter((e) => !delSet.has(e.id)) });
        }}
      >
        <Background gap={18} size={1} />
        <Controls />
        <Panel position="top-right" className="flex items-center gap-1.5">
          {!readOnly && onAutoLayout ? (
            <Button
              type="button"
              variant="outline"
              size="sm"
              className="h-7 bg-card/95 px-2.5 text-[11px] shadow-xs backdrop-blur-xs"
              onClick={() => {
                onAutoLayout();
                window.setTimeout(() => void fitView({ duration: 320, padding: 0.2 }), 40);
              }}
            >
              <IconLayoutAlignTop className="mr-1 size-3.5" />
              自动整理
            </Button>
          ) : null}
          <Button
            type="button"
            variant="outline"
            size="sm"
            className="h-7 bg-card/95 px-2.5 text-[11px] shadow-xs backdrop-blur-xs"
            onClick={() => void fitView({ duration: 320, padding: 0.2 })}
          >
            <IconFocusCentered className="mr-1 size-3.5" />
            居中视图
          </Button>
        </Panel>
        <MiniMap
          pannable
          zoomable
          nodeColor={(n) => {
            const sim = (n.data as RfNodeData | undefined)?.simState;
            if (sim === 'running') return 'var(--primary)';
            if (sim === 'done') return 'var(--success)';
            return n.selected ? 'var(--primary)' : 'var(--muted-foreground)';
          }}
          maskColor="color-mix(in oklch, var(--background) 70%, transparent)"
        />
      </ReactFlow>
    </div>
  );
}

export function ProXyFlowCanvas(props: ProXyFlowCanvasProps) {
  return (
    <ReactFlowProvider>
      <ProXyFlowCanvasInner {...props} />
    </ReactFlowProvider>
  );
}
