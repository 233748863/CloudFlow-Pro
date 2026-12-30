import * as React from 'react';
import {
  IconArrowBackUp,
  IconArrowForwardUp,
  IconBolt,
  IconCheck,
  IconClock,
  IconCode,
  IconGitBranch,
  IconGitFork,
  IconGitMerge,
  IconHandStop,
  IconLayoutColumns,
  IconLayoutGrid,
  IconLayoutRows,
  IconLayoutSidebarLeftCollapse,
  IconLayoutSidebarLeftExpand,
  IconMail,
  IconMaximize,
  IconPlayerPlay,
  IconPlayerStop,
  IconPlus,
  IconPointer,
  IconSearch,
  IconSubtask,
  IconTrash,
  IconUserCheck,
  IconUsersGroup,
  IconX,
  IconZoomIn,
  IconZoomOut,
} from '@tabler/icons-react';
import { Badge } from '@/components/ui/badge';
import { cn } from '@/lib/utils';

export type WorkflowNodeType =
  | 'START'
  | 'APPROVAL'
  | 'COUNTERSIGN'
  | 'EXCLUSIVE_GATEWAY'
  | 'PARALLEL_GATEWAY'
  | 'INCLUSIVE_GATEWAY'
  | 'CC'
  | 'TIMER'
  | 'HTTP_TRIGGER'
  | 'GROOVY_SCRIPT'
  | 'SUB_PROCESS'
  | 'END';

export type LayoutDirection = 'vertical' | 'horizontal';

export interface DesignerGraphNode {
  id: string;
  type: WorkflowNodeType | string;
  title: string;
  x: number;
  y: number;
  status?: string;
  properties?: Record<string, unknown>;
}

export interface DesignerGraphEdge {
  id: string;
  source: string;
  target: string;
  label?: string;
  condition?: string;
  isDefault?: boolean;
  status?: string;
}

export interface DesignerGraphModel {
  nodes: DesignerGraphNode[];
  edges: DesignerGraphEdge[];
}

export interface WorkflowRunAnimationState {
  running: boolean;
  activeNodeId: string | null;
  activeEdgeId: string | null;
  arrivedNodeId: string | null;
  completedNodeIds: string[];
  failedNodeIds?: string[];
  nodeDurations?: Record<string, number>;
}

interface NodeTypeMetaItem {
  label: string;
  groupLabel: string;
  description: string;
  accentHex: string;
  color: string;
  bg: string;
  tileBg: string;
  pillClass: string;
  icon: React.ComponentType<{ className?: string; stroke?: number }>;
}

export const NODE_TYPE_META: Record<string, NodeTypeMetaItem> = {
  START: {
    label: '开始节点',
    groupLabel: '起点',
    description: '员工提交申请表单后触发整个审批流',
    accentHex: '#2563eb',
    color: 'text-blue-600',
    bg: 'bg-blue-50 border-blue-200',
    tileBg: 'bg-blue-50 text-blue-600',
    pillClass: 'bg-blue-50 text-blue-700',
    icon: IconPlayerPlay,
  },
  APPROVAL: {
    label: '审批节点',
    groupLabel: '审批',
    description: '由直属主管、指定成员或角色进行单人/会签审批',
    accentHex: '#2563eb',
    color: 'text-blue-600',
    bg: 'bg-blue-50 border-blue-200',
    tileBg: 'bg-blue-50 text-blue-600',
    pillClass: 'bg-blue-50 text-blue-700',
    icon: IconUserCheck,
  },
  COUNTERSIGN: {
    label: '会签节点',
    groupLabel: '会签',
    description: '多位审批人共同参与，支持全员通过或按比例通过',
    accentHex: '#4f46e5',
    color: 'text-indigo-600',
    bg: 'bg-indigo-50 border-indigo-200',
    tileBg: 'bg-indigo-50 text-indigo-600',
    pillClass: 'bg-indigo-50 text-indigo-700',
    icon: IconUsersGroup,
  },
  CC: {
    label: '抄送节点',
    groupLabel: '通知',
    description: '流转经过时自动通知指定成员知悉单据内容',
    accentHex: '#0284c7',
    color: 'text-sky-600',
    bg: 'bg-sky-50 border-sky-200',
    tileBg: 'bg-sky-50 text-sky-600',
    pillClass: 'bg-sky-50 text-sky-700',
    icon: IconMail,
  },
  EXCLUSIVE_GATEWAY: {
    label: '条件网关',
    groupLabel: '分支',
    description: '按金额、天数等表单条件走唯一命中的分支路径',
    accentHex: '#d97706',
    color: 'text-amber-600',
    bg: 'bg-amber-50 border-amber-200',
    tileBg: 'bg-amber-50 text-amber-600',
    pillClass: 'bg-amber-50 text-amber-700',
    icon: IconGitBranch,
  },
  CONDITION: {
    label: '条件网关',
    groupLabel: '分支',
    description: '按表单字段条件分流到对应审批支路',
    accentHex: '#d97706',
    color: 'text-amber-600',
    bg: 'bg-amber-50 border-amber-200',
    tileBg: 'bg-amber-50 text-amber-600',
    pillClass: 'bg-amber-50 text-amber-700',
    icon: IconGitBranch,
  },
  PARALLEL_GATEWAY: {
    label: '并行网关',
    groupLabel: '并行',
    description: '同时开启多条审批支路并在汇聚点等待全部完成',
    accentHex: '#0891b2',
    color: 'text-cyan-600',
    bg: 'bg-cyan-50 border-cyan-200',
    tileBg: 'bg-cyan-50 text-cyan-600',
    pillClass: 'bg-cyan-50 text-cyan-700',
    icon: IconGitFork,
  },
  INCLUSIVE_GATEWAY: {
    label: '包含网关',
    groupLabel: '多路',
    description: '所有满足条件的支路都会同时触发执行',
    accentHex: '#0d9488',
    color: 'text-teal-600',
    bg: 'bg-teal-50 border-teal-200',
    tileBg: 'bg-teal-50 text-teal-600',
    pillClass: 'bg-teal-50 text-teal-700',
    icon: IconGitMerge,
  },
  TIMER: {
    label: '定时等待',
    groupLabel: '等待',
    description: '到达后暂停等待设定时长再自动继续向下流转',
    accentHex: '#ea580c',
    color: 'text-orange-600',
    bg: 'bg-orange-50 border-orange-200',
    tileBg: 'bg-orange-50 text-orange-600',
    pillClass: 'bg-orange-50 text-orange-700',
    icon: IconClock,
  },
  HTTP_TRIGGER: {
    label: '外部接口调用',
    groupLabel: '自动集成',
    description: '自动调用外部系统接口同步业务数据或状态',
    accentHex: '#7c3aed',
    color: 'text-violet-600',
    bg: 'bg-violet-50 border-violet-200',
    tileBg: 'bg-violet-50 text-violet-600',
    pillClass: 'bg-violet-50 text-violet-700',
    icon: IconBolt,
  },
  GROOVY_SCRIPT: {
    label: '自动规则节点',
    groupLabel: '自动规则',
    description: '按预设业务规则自动计算变量或执行校验逻辑',
    accentHex: '#9333ea',
    color: 'text-purple-600',
    bg: 'bg-purple-50 border-purple-200',
    tileBg: 'bg-purple-50 text-purple-600',
    pillClass: 'bg-purple-50 text-purple-700',
    icon: IconCode,
  },
  SUB_PROCESS: {
    label: '子流程',
    groupLabel: '子流程',
    description: '嵌套触发另一条独立审批流程并等待结果返回',
    accentHex: '#c026d3',
    color: 'text-fuchsia-600',
    bg: 'bg-fuchsia-50 border-fuchsia-200',
    tileBg: 'bg-fuchsia-50 text-fuchsia-600',
    pillClass: 'bg-fuchsia-50 text-fuchsia-700',
    icon: IconSubtask,
  },
  END: {
    label: '结束节点',
    groupLabel: '终点',
    description: '流程办结归档并回写业务单据最终审批状态',
    accentHex: '#16a34a',
    color: 'text-emerald-600',
    bg: 'bg-emerald-50 border-emerald-200',
    tileBg: 'bg-emerald-50 text-emerald-600',
    pillClass: 'bg-emerald-50 text-emerald-700',
    icon: IconPlayerStop,
  },
};

const PALETTE_GROUPS: Array<{ id: string; label: string; types: WorkflowNodeType[] }> = [
  { id: 'approval', label: '核心审批', types: ['APPROVAL', 'COUNTERSIGN', 'CC'] },
  { id: 'control', label: '流转控制', types: ['EXCLUSIVE_GATEWAY', 'PARALLEL_GATEWAY', 'INCLUSIVE_GATEWAY', 'END'] },
  { id: 'automation', label: '自动化扩展', types: ['TIMER', 'HTTP_TRIGGER', 'GROOVY_SCRIPT', 'SUB_PROCESS'] },
];

const NODE_W = 244;
const NODE_H = 84;
const NODE_TRACE_PATH = `M ${NODE_W / 2} 0 H ${NODE_W - 10} A 10 10 0 0 1 ${NODE_W} 10 V ${NODE_H - 10} A 10 10 0 0 1 ${NODE_W - 10} ${NODE_H} H 10 A 10 10 0 0 1 0 ${NODE_H - 10} V 10 A 10 10 0 0 1 10 0 Z`;

const APPROVER_TYPE_TEXT: Record<string, string> = {
  DIRECT_LEADER: '直属上级',
  DEPT_MANAGER: '部门主管',
  DEPT_LEADER: '直属上级',
  MULTI_LEVEL_MANAGER: '多级主管',
  USER: '指定成员',
  USERS: '指定成员',
  USER_LIST: '指定成员',
  ROLE: '指定角色',
  DEPT: '指定部门',
  INITIATOR: '发起人本人',
  INITIATOR_SELECTED: '发起人自选',
  INITIATOR_SELECT: '发起人自选',
  VARIABLE_USER: '表单字段选人',
};

const SIGN_MODE_TEXT: Record<string, string> = {
  SINGLE: '单人审批',
  ANY: '或签',
  OR: '或签',
  ALL: '全员会签',
  PERCENT: '按比例会签',
  SEQUENTIAL: '依次审批',
  WEIGHT: '票签权重',
};

const TOP_LEVEL_NODE_PROP_KEYS = [
  'approverType',
  'approverValue',
  'directorLevel',
  'directorFallback',
  'selectableScope',
  'rejectStrategy',
  'rejectToNodeKey',
  'approveSelf',
  'signType',
  'passPercent',
  'weightSource',
  'passWeight',
  'assigneeWeights',
  'slaHours',
  'slaAction',
  'allowAddSign',
  'allowReduceSign',
  'allowDelegate',
  'allowAgent',
  'allowUrge',
  'allowRollback',
  'allowCc',
  'allowSelection',
  'allowEdit',
  'branchStrategy',
  'joinNodeKey',
  'condition',
  'duration',
] as const;

function normalizeNodeProperties(rawNode: Record<string, unknown>): Record<string, unknown> {
  const nested =
    rawNode.properties && typeof rawNode.properties === 'object'
      ? { ...(rawNode.properties as Record<string, unknown>) }
      : {};
  const extraProps =
    rawNode.props && typeof rawNode.props === 'object'
      ? (rawNode.props as Record<string, unknown>)
      : {};
  const merged: Record<string, unknown> = { ...extraProps, ...nested };
  for (const key of TOP_LEVEL_NODE_PROP_KEYS) {
    if (rawNode[key] !== undefined && rawNode[key] !== null) {
      merged[key] = rawNode[key];
    }
  }
  const rawApprover = String(merged.approverType ?? '').toUpperCase();
  if (rawApprover === 'DEPT_LEADER') merged.approverType = 'DIRECT_LEADER';
  else if (rawApprover === 'INITIATOR_SELECT') merged.approverType = 'INITIATOR_SELECTED';
  else if (rawApprover === 'USERS' || rawApprover === 'USER_LIST') merged.approverType = 'USER';

  const rawSign = String(merged.signType ?? merged.signMode ?? '').toUpperCase();
  if (rawSign === 'OR') {
    merged.signType = 'ANY';
    merged.signMode = 'ANY';
  } else if (rawSign && rawSign !== 'SINGLE') {
    merged.signType = rawSign;
    merged.signMode = rawSign;
  } else if (!merged.signMode) {
    merged.signMode = 'SINGLE';
  }
  return merged;
}

function formatTimerSummary(raw: unknown): string {
  const str = String(raw ?? 'PT1H').trim().toUpperCase();
  const d = /^P(\d+)D$/.exec(str);
  if (d) return `等待 ${d[1]} 天`;
  const h = /^PT(\d+)H$/.exec(str);
  if (h) return `等待 ${h[1]} 小时`;
  const m = /^PT(\d+)M$/.exec(str);
  if (m) return `等待 ${m[1]} 分钟`;
  return '等待 1 小时';
}

function summarizeNodeProps(node: DesignerGraphNode, outCount: number): string {
  const props = node.properties ?? {};
  if (node.type === 'START') return '表单提交后自动发起';
  if (node.type === 'END') return '流程归档并通知发起人';
  if (node.type === 'APPROVAL' || node.type === 'COUNTERSIGN') {
    const aType = APPROVER_TYPE_TEXT[String(props.approverType ?? 'DIRECT_LEADER')] ?? '直属上级';
    const sMode = SIGN_MODE_TEXT[String(props.signType ?? props.signMode ?? 'SINGLE')] ?? '单人审批';
    return `${aType} · ${sMode}`;
  }
  if (node.type === 'TIMER') return formatTimerSummary(props.duration);
  if (node.type === 'EXCLUSIVE_GATEWAY' || node.type === 'CONDITION') {
    return outCount > 0 ? `已配置 ${outCount} 条条件分支` : '拖出连线配置条件分支';
  }
  if (node.type === 'PARALLEL_GATEWAY') return outCount > 0 ? `并行分流 ${outCount} 条支路` : '并行拆分支路';
  if (node.type === 'INCLUSIVE_GATEWAY') return outCount > 0 ? `多路分流 ${outCount} 条支路` : '按条件并行分流';
  if (node.type === 'CC') return '到达时自动抄送相关人';
  if (node.type === 'HTTP_TRIGGER') return '触发外部业务系统回调';
  if (node.type === 'GROOVY_SCRIPT') return '自动执行业务规则运算';
  if (node.type === 'SUB_PROCESS') return '触发关联子流程流转';
  return NODE_TYPE_META[node.type]?.label ?? '流程节点';
}

export function createDefaultGraphModel(): DesignerGraphModel {
  return {
    nodes: [
      { id: 'start_1', type: 'START', title: '发起申请', x: 220, y: 40, properties: {} },
      {
        id: 'approve_1',
        type: 'APPROVAL',
        title: '直属主管审批',
        x: 220,
        y: 196,
        properties: {
          approverType: 'DIRECT_LEADER',
          signMode: 'SINGLE',
          rejectStrategy: 'TO_INITIATOR',
          approveSelf: 'ALLOW',
        },
      },
      { id: 'end_1', type: 'END', title: '流程结束', x: 220, y: 352, properties: {} },
    ],
    edges: [
      { id: 'edge_1', source: 'start_1', target: 'approve_1' },
      { id: 'edge_2', source: 'approve_1', target: 'end_1' },
    ],
  };
}

export function parseModelJsonToGraph(modelJson?: string | null): DesignerGraphModel {
  if (!modelJson) return createDefaultGraphModel();
  try {
    const raw = JSON.parse(modelJson) as {
      nodes?: Array<Record<string, unknown>>;
      edges?: Array<Record<string, unknown>>;
    };
    const rawNodes = Array.isArray(raw.nodes) ? raw.nodes : [];
    const rawEdges = Array.isArray(raw.edges) ? raw.edges : [];
    if (rawNodes.length === 0) return createDefaultGraphModel();
    const nodes: DesignerGraphNode[] = rawNodes.map((n, idx) => {
      const pos = (n.position as { x?: number; y?: number } | undefined) ?? {};
      return {
        id: String(n.id ?? `node_${idx + 1}`),
        type: String(n.type ?? 'APPROVAL').toUpperCase(),
        title: String(n.title ?? n.label ?? n.name ?? n.id ?? `节点 ${idx + 1}`),
        x: typeof n.x === 'number' ? n.x : typeof pos.x === 'number' ? pos.x : 220,
        y: typeof n.y === 'number' ? n.y : typeof pos.y === 'number' ? pos.y : 40 + idx * 156,
        status: typeof n.status === 'string' ? n.status : undefined,
        properties: normalizeNodeProperties(n),
      };
    });
    const edges: DesignerGraphEdge[] = rawEdges.map((e, idx) => ({
      id: String(e.id ?? `edge_${idx + 1}`),
      source: String(e.source ?? e.sourceNodeId ?? ''),
      target: String(e.target ?? e.targetNodeId ?? ''),
      label: typeof e.label === 'string' ? e.label : undefined,
      condition: typeof e.condition === 'string' ? e.condition : undefined,
      isDefault: Boolean(e.isDefault),
      status: typeof e.status === 'string' ? e.status : undefined,
    }));
    return { nodes, edges: edges.filter((e) => e.source && e.target) };
  } catch {
    return createDefaultGraphModel();
  }
}

export function autoLayoutGraph(
  model: DesignerGraphModel,
  direction: LayoutDirection = 'vertical',
): DesignerGraphModel {
  if (model.nodes.length === 0) return model;
  const nodeMap = new Map<string, DesignerGraphNode>();
  const adj = new Map<string, string[]>();
  const inDegree = new Map<string, number>();

  for (const n of model.nodes) {
    nodeMap.set(n.id, n);
    adj.set(n.id, []);
    inDegree.set(n.id, 0);
  }
  for (const e of model.edges) {
    if (!nodeMap.has(e.source) || !nodeMap.has(e.target) || e.source === e.target) continue;
    adj.get(e.source)!.push(e.target);
    inDegree.set(e.target, (inDegree.get(e.target) ?? 0) + 1);
  }

  const startNodes = model.nodes.filter((n) => n.type === 'START');
  const roots =
    startNodes.length > 0
      ? startNodes
      : model.nodes.filter((n) => (inDegree.get(n.id) ?? 0) === 0 && n.type !== 'END');
  const depthMap = new Map<string, number>();
  const maxAllowedDepth = Math.max(1, model.nodes.length);
  const queue: string[] = [];

  for (const root of roots) {
    depthMap.set(root.id, 0);
    queue.push(root.id);
  }

  let head = 0;
  let guard = 0;
  const maxSteps = model.nodes.length * (model.edges.length + 2) + 16;
  while (head < queue.length && guard++ < maxSteps) {
    const curr = queue[head++];
    const d = depthMap.get(curr) ?? 0;
    if (d >= maxAllowedDepth) continue;
    for (const next of adj.get(curr) ?? []) {
      if (nodeMap.get(next)?.type === 'START') continue;
      const prevD = depthMap.get(next);
      if (prevD === undefined || prevD < d + 1) {
        depthMap.set(next, d + 1);
        queue.push(next);
      }
    }
  }

  // 主链路终点归位最末层
  let maxNonEndLayer = 0;
  for (const [id, layer] of depthMap.entries()) {
    if (nodeMap.get(id)?.type !== 'END') {
      maxNonEndLayer = Math.max(maxNonEndLayer, layer);
    }
  }
  for (const n of model.nodes) {
    if (n.type === 'END' && depthMap.has(n.id)) {
      depthMap.set(n.id, Math.max(depthMap.get(n.id) ?? 0, maxNonEndLayer + 1));
    }
  }

  const byLayer = new Map<number, DesignerGraphNode[]>();
  const detached: DesignerGraphNode[] = [];
  for (const n of model.nodes) {
    const layer = depthMap.get(n.id);
    if (layer === undefined) {
      detached.push(n);
    } else {
      const list = byLayer.get(layer) ?? [];
      list.push(n);
      byLayer.set(layer, list);
    }
  }

  const positioned = new Map<string, { x: number; y: number }>();

  if (direction === 'vertical') {
    const COL_GAP = NODE_W + 64;
    const ROW_GAP = NODE_H + 72;
    const CENTER_X = 360;
    const ORIGIN_Y = 48;
    let maxLayerIdx = 0;

    for (const [layer, list] of byLayer.entries()) {
      maxLayerIdx = Math.max(maxLayerIdx, layer);
      const totalW = (list.length - 1) * COL_GAP;
      list.forEach((n, idx) => {
        positioned.set(n.id, {
          x: Math.round(CENTER_X - totalW / 2 + idx * COL_GAP),
          y: ORIGIN_Y + layer * ROW_GAP,
        });
      });
    }

    if (detached.length > 0) {
      // 未连线独立节点整齐排在主流程右侧或下方网格（最多 3 列），清晰可区分
      const startY = ORIGIN_Y + (maxLayerIdx + 1) * ROW_GAP + 36;
      const cols = Math.min(3, detached.length);
      const totalW = (cols - 1) * COL_GAP;
      detached.forEach((n, idx) => {
        const row = Math.floor(idx / 3);
        const col = idx % 3;
        positioned.set(n.id, {
          x: Math.round(CENTER_X - totalW / 2 + col * COL_GAP),
          y: startY + row * ROW_GAP,
        });
      });
    }
  } else {
    const COL_GAP = NODE_W + 68;
    const ROW_GAP = NODE_H + 56;
    const ORIGIN_X = 56;
    const CENTER_Y = 240;
    let maxRowCount = 1;
    for (const list of byLayer.values()) maxRowCount = Math.max(maxRowCount, list.length);

    for (const [layer, list] of byLayer.entries()) {
      const totalH = (list.length - 1) * ROW_GAP;
      list.forEach((n, idx) => {
        positioned.set(n.id, {
          x: ORIGIN_X + layer * COL_GAP,
          y: Math.max(48, Math.round(CENTER_Y - totalH / 2 + idx * ROW_GAP)),
        });
      });
    }

    if (detached.length > 0) {
      const baseY = Math.max(48, Math.round(CENTER_Y + (maxRowCount * ROW_GAP) / 2 + 56));
      detached.forEach((n, idx) => {
        const row = Math.floor(idx / 4);
        const col = idx % 4;
        positioned.set(n.id, {
          x: ORIGIN_X + col * COL_GAP,
          y: baseY + row * ROW_GAP,
        });
      });
    }
  }

  return {
    ...model,
    nodes: model.nodes.map((n) => ({ ...n, ...(positioned.get(n.id) ?? { x: n.x, y: n.y }) })),
  };
}

function getPortPoint(
  node: DesignerGraphNode,
  side: 'in' | 'out',
  direction: LayoutDirection,
  portSlot: 'center' | 'yes' | 'no' = 'center',
): { x: number; y: number } {
  if (direction === 'vertical') {
    if (side === 'in') return { x: node.x + NODE_W / 2, y: node.y };
    const ratio = portSlot === 'yes' ? 0.3 : portSlot === 'no' ? 0.7 : 0.5;
    return { x: node.x + NODE_W * ratio, y: node.y + NODE_H };
  }
  if (side === 'in') return { x: node.x, y: node.y + NODE_H / 2 };
  const ratio = portSlot === 'yes' ? 0.32 : portSlot === 'no' ? 0.68 : 0.5;
  return { x: node.x + NODE_W, y: node.y + NODE_H * ratio };
}

function buildEdgePath(
  from: { x: number; y: number },
  to: { x: number; y: number },
  direction: LayoutDirection,
): { d: string; midX: number; midY: number } {
  if (direction === 'vertical') {
    const dy = to.y - from.y;
    if (dy >= 24) {
      const bend = Math.max(42, Math.min(130, dy * 0.48));
      return {
        d: `M ${from.x} ${from.y} C ${from.x} ${from.y + bend}, ${to.x} ${to.y - bend}, ${to.x} ${to.y}`,
        midX: (from.x + to.x) / 2,
        midY: (from.y + to.y) / 2,
      };
    }
    // 目标在上方（回环连线）：从右侧平缓绕回
    const sideOffset = Math.max(from.x, to.x) + NODE_W * 0.65 + 36;
    return {
      d: `M ${from.x} ${from.y} C ${sideOffset} ${from.y + 44}, ${sideOffset} ${to.y - 44}, ${to.x} ${to.y}`,
      midX: sideOffset - 16,
      midY: (from.y + to.y) / 2,
    };
  }

  const dx = to.x - from.x;
  if (dx >= 24) {
    const bend = Math.max(42, Math.min(140, dx * 0.45));
    return {
      d: `M ${from.x} ${from.y} C ${from.x + bend} ${from.y}, ${to.x - bend} ${to.y}, ${to.x} ${to.y}`,
      midX: (from.x + to.x) / 2,
      midY: (from.y + to.y) / 2 - 8,
    };
  }
  const loopY = Math.max(from.y, to.y) + NODE_H * 0.8 + 44;
  return {
    d: `M ${from.x} ${from.y} C ${from.x + 48} ${loopY}, ${to.x - 48} ${loopY}, ${to.x} ${to.y}`,
    midX: (from.x + to.x) / 2,
    midY: loopY - 8,
  };
}

/** 源自 ui-vault workflow-builder 的 SVG 渐变流光脉冲（requestAnimationFrame 驱动） */
function EdgeFlowBeam({ d, color }: { d: string; color: string }) {
  const pathRef = React.useRef<SVGPathElement | null>(null);
  const gradRef = React.useRef<SVGLinearGradientElement | null>(null);
  const gradId = React.useId();

  React.useEffect(() => {
    const pathEl = pathRef.current;
    const gradEl = gradRef.current;
    if (!pathEl || !gradEl) return;
    const total = pathEl.getTotalLength();
    if (!total) return;

    const beamLen = Math.max(48, total * 0.48);
    const duration = 560;
    const ease = (t: number) => (t < 0.5 ? 4 * t * t * t : 1 - Math.pow(-2 * t + 2, 3) / 2);
    const startAt = performance.now();
    let rafId = 0;

    const step = (now: number) => {
      const progress = Math.min((now - startAt) / duration, 1);
      const head = ease(progress) * total;
      const tail = Math.max(0, head - beamLen);
      pathEl.setAttribute('stroke-dasharray', `${tail} 0 ${head - tail} ${total}`);
      const p1 = pathEl.getPointAtLength(tail);
      const p2 = pathEl.getPointAtLength(head);
      gradEl.setAttribute('x1', String(p1.x));
      gradEl.setAttribute('y1', String(p1.y));
      gradEl.setAttribute('x2', String(p2.x));
      gradEl.setAttribute('y2', String(p2.y));
      if (progress < 1) {
        rafId = window.requestAnimationFrame(step);
      }
    };

    pathEl.setAttribute('stroke-dasharray', `0 ${total}`);
    rafId = window.requestAnimationFrame(step);
    return () => window.cancelAnimationFrame(rafId);
  }, [d]);

  return (
    <g className="cf-wf-flow pointer-events-none">
      <defs>
        <linearGradient ref={gradRef} id={gradId} gradientUnits="userSpaceOnUse">
          <stop offset="0%" stopColor={color} stopOpacity={0} />
          <stop offset="100%" stopColor={color} stopOpacity={1} />
        </linearGradient>
      </defs>
      <path
        ref={pathRef}
        d={d}
        fill="none"
        stroke={`url(#${gradId})`}
        strokeWidth={2.6}
        strokeLinecap="round"
      />
    </g>
  );
}

export interface ProcessGraphCanvasProps {
  model: DesignerGraphModel;
  onChange?: (next: DesignerGraphModel) => void;
  readOnly?: boolean;
  selectedNodeId?: string | null;
  selectedEdgeId?: string | null;
  onSelectNode?: (nodeId: string | null) => void;
  onSelectEdge?: (edgeId: string | null) => void;
  highlightedNodeIds?: string[];
  runAnimation?: WorkflowRunAnimationState | null;
  onRunSimulation?: () => void;
  onStopSimulation?: () => void;
  rightPanelWidth?: number;
  className?: string;
}

export function ProcessGraphCanvas({
  model,
  onChange,
  readOnly = false,
  selectedNodeId,
  selectedEdgeId,
  onSelectNode,
  onSelectEdge,
  highlightedNodeIds,
  runAnimation,
  onRunSimulation,
  onStopSimulation,
  rightPanelWidth = 0,
  className,
}: ProcessGraphCanvasProps) {
  const viewportRef = React.useRef<HTMLDivElement | null>(null);
  const [direction, setDirection] = React.useState<LayoutDirection>(() => {
    if (model.nodes.length >= 2) {
      const xs = model.nodes.map((n) => n.x);
      const ys = model.nodes.map((n) => n.y);
      const spanX = Math.max(...xs) - Math.min(...xs);
      const spanY = Math.max(...ys) - Math.min(...ys);
      return spanX > spanY * 1.3 ? 'horizontal' : 'vertical';
    }
    return 'vertical';
  });

  const [paletteOpen, setPaletteOpen] = React.useState(!readOnly);
  const [paletteQuery, setPaletteQuery] = React.useState('');
  const [tool, setTool] = React.useState<'select' | 'hand'>('select');
  const [spaceDown, setSpaceDown] = React.useState(false);

  const [pan, setPan] = React.useState<{ x: number; y: number }>({ x: 0, y: 0 });
  const [zoom, setZoom] = React.useState<number>(0.92);
  const [smoothCamera, setSmoothCamera] = React.useState<boolean>(false);
  const smoothTimerRef = React.useRef<number | null>(null);
  const didInitialFitRef = React.useRef(false);

  // 历史栈（撤销/重做）
  const [past, setPast] = React.useState<DesignerGraphModel[]>([]);
  const [future, setFuture] = React.useState<DesignerGraphModel[]>([]);
  const modelRef = React.useRef(model);
  modelRef.current = model;

  const commitChange = React.useCallback(
    (next: DesignerGraphModel, recordHistory = true) => {
      if (!onChange) return;
      if (recordHistory) {
        setPast((prev) => [...prev.slice(-39), modelRef.current]);
        setFuture([]);
      }
      onChange(next);
    },
    [onChange],
  );

  const undo = React.useCallback(() => {
    if (!onChange || past.length === 0) return;
    const prev = past[past.length - 1];
    setPast((arr) => arr.slice(0, -1));
    setFuture((arr) => [modelRef.current, ...arr.slice(0, 39)]);
    onChange(prev);
  }, [onChange, past]);

  const redo = React.useCallback(() => {
    if (!onChange || future.length === 0) return;
    const next = future[0];
    setFuture((arr) => arr.slice(1));
    setPast((arr) => [...arr.slice(-39), modelRef.current]);
    onChange(next);
  }, [onChange, future]);

  // 节点拖拽、画布平移、端口磁吸拉线、左侧物料库拖放状态
  const [panning, setPanning] = React.useState(false);
  const panStartRef = React.useRef<{ clientX: number; clientY: number; originX: number; originY: number } | null>(null);

  const [draggingNodeId, setDraggingNodeId] = React.useState<string | null>(null);
  const nodeDragRef = React.useRef<{
    nodeId: string;
    startClientX: number;
    startClientY: number;
    originX: number;
    originY: number;
    moved: boolean;
    snapshot: DesignerGraphModel;
  } | null>(null);
  const suppressClickRef = React.useRef(false);

  const [wireState, setWireState] = React.useState<{
    sourceId: string;
    portSlot: 'center' | 'yes' | 'no';
    from: { x: number; y: number };
    cursor: { x: number; y: number };
    snapTargetId: string | null;
  } | null>(null);

  const [paletteDrag, setPaletteDrag] = React.useState<{
    type: WorkflowNodeType;
    clientX: number;
    clientY: number;
    active: boolean;
    overCanvas: boolean;
    startClientX: number;
    startClientY: number;
  } | null>(null);

  const [quickAddMenu, setQuickAddMenu] = React.useState<{
    sourceId: string;
    portSlot: 'center' | 'yes' | 'no';
    worldX: number;
    worldY: number;
  } | null>(null);

  const highlightSet = React.useMemo(() => new Set(highlightedNodeIds ?? []), [highlightedNodeIds]);
  const completedSet = React.useMemo(
    () => new Set(runAnimation?.completedNodeIds ?? []),
    [runAnimation?.completedNodeIds],
  );
  const failedSet = React.useMemo(
    () => new Set(runAnimation?.failedNodeIds ?? []),
    [runAnimation?.failedNodeIds],
  );

  const nodeById = React.useMemo(() => {
    const map = new Map<string, DesignerGraphNode>();
    for (const n of model.nodes) map.set(n.id, n);
    return map;
  }, [model.nodes]);

  const triggerSmoothCamera = React.useCallback(() => {
    setSmoothCamera(true);
    if (smoothTimerRef.current !== null) window.clearTimeout(smoothTimerRef.current);
    smoothTimerRef.current = window.setTimeout(() => {
      setSmoothCamera(false);
      smoothTimerRef.current = null;
    }, 450);
  }, []);

  React.useEffect(() => {
    return () => {
      if (smoothTimerRef.current !== null) window.clearTimeout(smoothTimerRef.current);
    };
  }, []);

  const fitToView = React.useCallback(
    (targetModel: DesignerGraphModel = modelRef.current, smooth = true) => {
      const el = viewportRef.current;
      if (!el || targetModel.nodes.length === 0) return;
      const rect = el.getBoundingClientRect();
      if (rect.width <= 0 || rect.height <= 0) return;

      const leftInset = !readOnly && paletteOpen ? 236 : 20;
      const rightInset = !readOnly ? rightPanelWidth + 20 : 20;
      const topInset = 32;
      const bottomInset = readOnly ? 24 : 74;

      const safeW = Math.max(180, rect.width - leftInset - rightInset);
      const safeH = Math.max(160, rect.height - topInset - bottomInset);

      const minX = Math.min(...targetModel.nodes.map((n) => n.x)) - 24;
      const maxX = Math.max(...targetModel.nodes.map((n) => n.x + NODE_W)) + 24;
      const minY = Math.min(...targetModel.nodes.map((n) => n.y)) - 34;
      const maxY = Math.max(...targetModel.nodes.map((n) => n.y + NODE_H)) + 34;

      const boxW = Math.max(NODE_W + 48, maxX - minX);
      const boxH = Math.max(NODE_H + 68, maxY - minY);

      const nextZoom = Math.max(
        0.22,
        Math.min(1, Number(Math.min(safeW / boxW, safeH / boxH).toFixed(2))),
      );
      const nextPanX = Math.round(leftInset + (safeW - boxW * nextZoom) / 2 - minX * nextZoom);
      const nextPanY = Math.round(topInset + (safeH - boxH * nextZoom) / 2 - minY * nextZoom);

      if (smooth) triggerSmoothCamera();
      setZoom(nextZoom);
      setPan({ x: nextPanX, y: nextPanY });
    },
    [paletteOpen, readOnly, rightPanelWidth, triggerSmoothCamera],
  );

  // 首次挂载自动居中适应视口
  React.useLayoutEffect(() => {
    if (didInitialFitRef.current || model.nodes.length === 0) return;
    const raf = window.requestAnimationFrame(() => {
      fitToView(model, false);
      didInitialFitRef.current = true;
    });
    return () => window.cancelAnimationFrame(raf);
  }, [fitToView, model]);

  // 只读模式尺寸变化时自动适应
  React.useEffect(() => {
    if (!readOnly || !viewportRef.current) return;
    const el = viewportRef.current;
    const ro = new ResizeObserver(() => fitToView(modelRef.current, false));
    ro.observe(el);
    return () => ro.disconnect();
  }, [readOnly, fitToView]);

  // 试跑流光期间平滑跟随当前执行节点
  React.useEffect(() => {
    const activeId = runAnimation?.activeNodeId;
    if (!activeId || !viewportRef.current) return;
    const node = nodeById.get(activeId);
    if (!node) return;
    const rect = viewportRef.current.getBoundingClientRect();
    const leftInset = !readOnly && paletteOpen ? 236 : 20;
    const rightInset = !readOnly ? rightPanelWidth + 20 : 20;
    const centerScreenX = leftInset + (rect.width - leftInset - rightInset) / 2;
    const centerScreenY = (rect.height - 64) / 2;

    const nodeScreenX = pan.x + (node.x + NODE_W / 2) * zoom;
    const nodeScreenY = pan.y + (node.y + NODE_H / 2) * zoom;
    const outOfSafe =
      nodeScreenX < leftInset + 60 ||
      nodeScreenX > rect.width - rightInset - 60 ||
      nodeScreenY < 60 ||
      nodeScreenY > rect.height - 100;
    if (outOfSafe) {
      triggerSmoothCamera();
      setPan({
        x: Math.round(centerScreenX - (node.x + NODE_W / 2) * zoom),
        y: Math.round(centerScreenY - (node.y + NODE_H / 2) * zoom),
      });
    }
  }, [nodeById, paletteOpen, pan.x, pan.y, readOnly, rightPanelWidth, runAnimation?.activeNodeId, triggerSmoothCamera, zoom]);

  const screenToWorld = React.useCallback(
    (clientX: number, clientY: number) => {
      const rect = viewportRef.current?.getBoundingClientRect();
      if (!rect) return { x: 200, y: 120 };
      return {
        x: (clientX - rect.left - pan.x) / zoom,
        y: (clientY - rect.top - pan.y) / zoom,
      };
    },
    [pan.x, pan.y, zoom],
  );

  const createNodeObject = React.useCallback((type: WorkflowNodeType, x: number, y: number): DesignerGraphNode => {
    const meta = NODE_TYPE_META[type] ?? NODE_TYPE_META.APPROVAL;
    const suffix = `${Date.now().toString(36).slice(-4)}${Math.floor(Math.random() * 36).toString(36)}`;
    return {
      id: `${type.toLowerCase()}_${suffix}`,
      type,
      title: meta.label,
      x: Math.round(x),
      y: Math.round(y),
      properties:
        type === 'APPROVAL'
          ? {
              approverType: 'DIRECT_LEADER',
              signMode: 'SINGLE',
              rejectStrategy: 'TO_INITIATOR',
              approveSelf: 'ALLOW',
            }
          : type === 'COUNTERSIGN'
            ? {
                approverType: 'USER',
                signMode: 'ALL',
                signType: 'ALL',
                passPercent: 100,
                rejectStrategy: 'TO_INITIATOR',
                approveSelf: 'ALLOW',
              }
            : type === 'TIMER'
              ? { duration: 'PT1H' }
              : {},
    };
  }, []);

  /**
   * 新增节点：
   * 1) 若显式传入坐标 (dropWorldPos)：直接放到用户拖放的精确空白处，不强行连线！
   * 2) 若显式传入 connectFromId（点出端口 `+` 按钮）：放在端口正下方/右侧并建立连接；
   * 3) 若用户点击左侧物料项且【未选中画布上任何节点】：直接放到当前可视区中央空闲处，绝不偷偷续接旧节点！
   * 4) 若用户点击左侧物料项且【明确选中了某个非结束节点】：放到其下方/右侧并建连。
   */
  const addNode = React.useCallback(
    (
      type: WorkflowNodeType,
      options?: {
        dropWorldPos?: { x: number; y: number };
        connectFromId?: string;
        portSlot?: 'center' | 'yes' | 'no';
      },
    ) => {
      if (!onChange) return;
      const cur = modelRef.current;

      // 情况 1：拖放到画布精确坐标 -> 纯独立投放，不强行续接
      if (options?.dropWorldPos) {
        const newNode = createNodeObject(
          type,
          options.dropWorldPos.x - NODE_W / 2,
          options.dropWorldPos.y - NODE_H / 2,
        );
        commitChange({ nodes: [...cur.nodes, newNode], edges: cur.edges });
        onSelectNode?.(newNode.id);
        onSelectEdge?.(null);
        return;
      }

      // 情况 2：来自端口 `+` 或已明确选中的非结束节点
      const explicitSourceId = options?.connectFromId;
      const selectedAnchor =
        !explicitSourceId && selectedNodeId
          ? cur.nodes.find((n) => n.id === selectedNodeId && n.type !== 'END') ?? null
          : null;
      const sourceNode = explicitSourceId
        ? cur.nodes.find((n) => n.id === explicitSourceId) ?? null
        : selectedAnchor;

      if (sourceNode) {
        const existingOut = cur.edges.filter((e) => e.source === sourceNode.id);
        const offsetIndex = existingOut.length;
        const nextX =
          direction === 'vertical'
            ? sourceNode.x + (options?.portSlot === 'yes' ? -150 : options?.portSlot === 'no' ? 150 : offsetIndex * (NODE_W + 40))
            : sourceNode.x + NODE_W + 76;
        const nextY =
          direction === 'vertical'
            ? sourceNode.y + NODE_H + 76
            : sourceNode.y + (options?.portSlot === 'yes' ? -72 : options?.portSlot === 'no' ? 72 : offsetIndex * (NODE_H + 40));

        const newNode = createNodeObject(type, nextX, nextY);
        const edgeSuffix = `${Date.now().toString(36).slice(-4)}${Math.floor(Math.random() * 36).toString(36)}`;
        const newEdge: DesignerGraphEdge = {
          id: `edge_${edgeSuffix}`,
          source: sourceNode.id,
          target: newNode.id,
          isDefault: options?.portSlot === 'no' ? true : undefined,
          label: options?.portSlot === 'yes' ? '满足条件' : options?.portSlot === 'no' ? '默认兜底' : undefined,
        };
        commitChange({
          nodes: [...cur.nodes, newNode],
          edges: [...cur.edges, newEdge],
        });
        onSelectNode?.(newNode.id);
        onSelectEdge?.(null);
        return;
      }

      // 情况 3：未选中画布上任何节点（或选中了结束节点）-> 直接放在当前视口中央空闲位，不自动乱连！
      const rect = viewportRef.current?.getBoundingClientRect();
      const leftInset = !readOnly && paletteOpen ? 236 : 20;
      const rightInset = !readOnly ? rightPanelWidth + 20 : 20;
      const centerClientX = rect ? rect.left + leftInset + (rect.width - leftInset - rightInset) / 2 : 520;
      const centerClientY = rect ? rect.top + (rect.height - 64) / 2 : 300;
      const centerWorld = screenToWorld(centerClientX, centerClientY);

      let targetX = Math.round(centerWorld.x - NODE_W / 2);
      let targetY = Math.round(centerWorld.y - NODE_H / 2);
      // 避让已有重叠位置
      for (let attempt = 0; attempt < 18; attempt++) {
        const collides = cur.nodes.some(
          (n) => Math.abs(n.x - targetX) < 36 && Math.abs(n.y - targetY) < 36,
        );
        if (!collides) break;
        targetX += 36;
        targetY += 36;
      }

      const newNode = createNodeObject(type, targetX, targetY);
      commitChange({ nodes: [...cur.nodes, newNode], edges: cur.edges });
      onSelectNode?.(newNode.id);
      onSelectEdge?.(null);
    },
    [
      commitChange,
      createNodeObject,
      direction,
      onChange,
      onSelectEdge,
      onSelectNode,
      paletteOpen,
      readOnly,
      rightPanelWidth,
      screenToWorld,
      selectedNodeId,
    ],
  );

  const deleteSelected = React.useCallback(() => {
    if (readOnly || !onChange) return;
    const cur = modelRef.current;
    if (selectedNodeId) {
      commitChange({
        nodes: cur.nodes.filter((n) => n.id !== selectedNodeId),
        edges: cur.edges.filter((e) => e.source !== selectedNodeId && e.target !== selectedNodeId),
      });
      onSelectNode?.(null);
    } else if (selectedEdgeId) {
      commitChange({
        ...cur,
        edges: cur.edges.filter((e) => e.id !== selectedEdgeId),
      });
      onSelectEdge?.(null);
    }
  }, [commitChange, onChange, onSelectEdge, onSelectNode, readOnly, selectedEdgeId, selectedNodeId]);

  // 全局快捷键：Space 平移、Delete 删除、Ctrl+Z / Ctrl+Y 撤销重做、Esc 取消弹窗/选中
  React.useEffect(() => {
    if (readOnly) return;
    const isTyping = (target: EventTarget | null) => {
      if (!(target instanceof HTMLElement)) return false;
      const tag = target.tagName;
      return tag === 'INPUT' || tag === 'TEXTAREA' || target.isContentEditable;
    };
    const onKeyDown = (e: KeyboardEvent) => {
      if (isTyping(e.target)) return;
      if (e.code === 'Space') {
        e.preventDefault();
        setSpaceDown(true);
      } else if ((e.ctrlKey || e.metaKey) && e.key.toLowerCase() === 'z') {
        e.preventDefault();
        if (e.shiftKey) redo();
        else undo();
      } else if ((e.ctrlKey || e.metaKey) && e.key.toLowerCase() === 'y') {
        e.preventDefault();
        redo();
      } else if (e.key === 'Delete' || e.key === 'Backspace') {
        if (selectedNodeId || selectedEdgeId) {
          e.preventDefault();
          deleteSelected();
        }
      } else if (e.key === 'Escape') {
        setWireState(null);
        setQuickAddMenu(null);
        setPaletteDrag(null);
        onSelectNode?.(null);
        onSelectEdge?.(null);
      } else if (e.key.toLowerCase() === 'v') {
        setTool('select');
      } else if (e.key.toLowerCase() === 'h') {
        setTool('hand');
      }
    };
    const onKeyUp = (e: KeyboardEvent) => {
      if (e.code === 'Space') setSpaceDown(false);
    };
    window.addEventListener('keydown', onKeyDown);
    window.addEventListener('keyup', onKeyUp);
    return () => {
      window.removeEventListener('keydown', onKeyDown);
      window.removeEventListener('keyup', onKeyUp);
    };
  }, [deleteSelected, onSelectEdge, onSelectNode, readOnly, redo, selectedEdgeId, selectedNodeId, undo]);

  // 端口磁吸连线：监听 window pointermove / pointerup
  React.useEffect(() => {
    if (!wireState) return;
    const onMove = (ev: PointerEvent) => {
      const world = screenToWorld(ev.clientX, ev.clientY);
      const cur = modelRef.current;
      let snapId: string | null = null;
      let bestDist = 46;

      for (const n of cur.nodes) {
        if (n.id === wireState.sourceId || n.type === 'START') continue;
        const alreadyLinked = cur.edges.some(
          (edge) => edge.source === wireState.sourceId && edge.target === n.id,
        );
        if (alreadyLinked) continue;
        const inPt = getPortPoint(n, 'in', direction);
        const distPort = Math.hypot(world.x - inPt.x, world.y - inPt.y);
        const insideCard =
          world.x >= n.x - 10 &&
          world.x <= n.x + NODE_W + 10 &&
          world.y >= n.y - 14 &&
          world.y <= n.y + NODE_H + 10;
        if (distPort < bestDist) {
          bestDist = distPort;
          snapId = n.id;
        } else if (insideCard && !snapId) {
          snapId = n.id;
        }
      }

      setWireState((prev) =>
        prev
          ? {
              ...prev,
              cursor: snapId ? getPortPoint(cur.nodes.find((x) => x.id === snapId)!, 'in', direction) : world,
              snapTargetId: snapId,
            }
          : null,
      );
    };

    const onUp = () => {
      setWireState((prev) => {
        if (prev?.snapTargetId && onChange) {
          const cur = modelRef.current;
          const exists = cur.edges.some(
            (e) => e.source === prev.sourceId && e.target === prev.snapTargetId,
          );
          if (!exists) {
            const suffix = `${Date.now().toString(36).slice(-4)}${Math.floor(Math.random() * 36).toString(36)}`;
            commitChange({
              ...cur,
              edges: [
                ...cur.edges,
                {
                  id: `edge_${suffix}`,
                  source: prev.sourceId,
                  target: prev.snapTargetId,
                  isDefault: prev.portSlot === 'no' ? true : undefined,
                  label: prev.portSlot === 'yes' ? '满足条件' : prev.portSlot === 'no' ? '默认兜底' : undefined,
                },
              ],
            });
          }
        }
        return null;
      });
    };

    window.addEventListener('pointermove', onMove);
    window.addEventListener('pointerup', onUp);
    return () => {
      window.removeEventListener('pointermove', onMove);
      window.removeEventListener('pointerup', onUp);
    };
  }, [commitChange, direction, onChange, screenToWorld, wireState !== null]);

  // 左侧物料库点击/拖放：使用 ref + 同步事件监听，确保极快点击（<16ms）与拖拽都 100% 灵敏响应
  const addNodeRef = React.useRef(addNode);
  addNodeRef.current = addNode;
  const screenToWorldRef = React.useRef(screenToWorld);
  screenToWorldRef.current = screenToWorld;
  const paletteOpenRef = React.useRef(paletteOpen);
  paletteOpenRef.current = paletteOpen;
  const rightPanelWidthRef = React.useRef(rightPanelWidth);
  rightPanelWidthRef.current = rightPanelWidth;

  const startPalettePointer = React.useCallback((e: React.PointerEvent, type: WorkflowNodeType) => {
    if (e.button !== 0) return;
    e.preventDefault();
    const startX = e.clientX;
    const startY = e.clientY;
    let moved = false;

    const isOverCanvas = (cx: number, cy: number) => {
      const rect = viewportRef.current?.getBoundingClientRect();
      if (!rect) return false;
      return (
        cx >= rect.left + (paletteOpenRef.current ? 228 : 0) &&
        cx <= rect.right - rightPanelWidthRef.current &&
        cy >= rect.top &&
        cy <= rect.bottom
      );
    };

    const onMove = (ev: PointerEvent) => {
      const dist = Math.hypot(ev.clientX - startX, ev.clientY - startY);
      if (!moved && dist > 6) moved = true;
      if (moved) {
        setPaletteDrag({
          type,
          clientX: ev.clientX,
          clientY: ev.clientY,
          startClientX: startX,
          startClientY: startY,
          active: true,
          overCanvas: isOverCanvas(ev.clientX, ev.clientY),
        });
      }
    };

    const onUp = (ev: PointerEvent) => {
      window.removeEventListener('pointermove', onMove);
      window.removeEventListener('pointerup', onUp);
      window.removeEventListener('pointercancel', onUp);
      setPaletteDrag(null);
      if (!moved) {
        addNodeRef.current(type);
        return;
      }
      if (isOverCanvas(ev.clientX, ev.clientY)) {
        addNodeRef.current(type, { dropWorldPos: screenToWorldRef.current(ev.clientX, ev.clientY) });
      }
    };

    window.addEventListener('pointermove', onMove);
    window.addEventListener('pointerup', onUp);
    window.addEventListener('pointercancel', onUp);
  }, []);

  // 滚轮缩放 & 平移
  const handleWheel = (e: React.WheelEvent<HTMLDivElement>) => {
    e.preventDefault();
    if (e.ctrlKey || e.metaKey) {
      const rect = viewportRef.current?.getBoundingClientRect();
      if (!rect) return;
      const factor = e.deltaY < 0 ? 1.1 : 0.91;
      const nextZoom = Math.max(0.22, Math.min(1.6, Number((zoom * factor).toFixed(2))));
      const mx = e.clientX - rect.left;
      const my = e.clientY - rect.top;
      const wx = (mx - pan.x) / zoom;
      const wy = (my - pan.y) / zoom;
      setZoom(nextZoom);
      setPan({ x: Math.round(mx - wx * nextZoom), y: Math.round(my - wy * nextZoom) });
    } else {
      setPan((prev) => ({ x: Math.round(prev.x - e.deltaX), y: Math.round(prev.y - e.deltaY) }));
    }
  };

  // 画布空白区平移
  const handleViewportPointerDown = (e: React.PointerEvent<HTMLDivElement>) => {
    if (e.button !== 0 && e.button !== 1) return;
    if (quickAddMenu) setQuickAddMenu(null);
    const shouldPan = e.button === 1 || tool === 'hand' || spaceDown || e.target === e.currentTarget;
    if (!shouldPan) return;
    panStartRef.current = {
      clientX: e.clientX,
      clientY: e.clientY,
      originX: pan.x,
      originY: pan.y,
    };
    setPanning(true);
    e.currentTarget.setPointerCapture(e.pointerId);
  };

  const handleViewportPointerMove = (e: React.PointerEvent<HTMLDivElement>) => {
    const drag = panStartRef.current;
    if (!drag) return;
    const dx = e.clientX - drag.clientX;
    const dy = e.clientY - drag.clientY;
    if (Math.hypot(dx, dy) > 4) suppressClickRef.current = true;
    setPan({ x: Math.round(drag.originX + dx), y: Math.round(drag.originY + dy) });
  };

  const handleViewportPointerUp = (e: React.PointerEvent<HTMLDivElement>) => {
    if (!panStartRef.current) return;
    panStartRef.current = null;
    setPanning(false);
    window.setTimeout(() => {
      suppressClickRef.current = false;
    }, 0);
    try {
      e.currentTarget.releasePointerCapture(e.pointerId);
    } catch {
      // ignore
    }
  };

  // 节点自由拖动
  const handleNodePointerDown = (e: React.PointerEvent<HTMLDivElement>, node: DesignerGraphNode) => {
    if (readOnly || !onChange || tool === 'hand' || spaceDown || e.button !== 0) return;
    e.stopPropagation();
    nodeDragRef.current = {
      nodeId: node.id,
      startClientX: e.clientX,
      startClientY: e.clientY,
      originX: node.x,
      originY: node.y,
      moved: false,
      snapshot: modelRef.current,
    };
    setDraggingNodeId(node.id);
    e.currentTarget.setPointerCapture(e.pointerId);
  };

  const handleNodePointerMove = (e: React.PointerEvent<HTMLDivElement>) => {
    const drag = nodeDragRef.current;
    if (!drag || !onChange) return;
    const dx = (e.clientX - drag.startClientX) / zoom;
    const dy = (e.clientY - drag.startClientY) / zoom;
    if (!drag.moved && Math.hypot(dx, dy) > 3) drag.moved = true;
    if (!drag.moved) return;
    const nextX = Math.round((drag.originX + dx) / 8) * 8;
    const nextY = Math.round((drag.originY + dy) / 8) * 8;
    onChange({
      ...modelRef.current,
      nodes: modelRef.current.nodes.map((n) => (n.id === drag.nodeId ? { ...n, x: nextX, y: nextY } : n)),
    });
  };

  const handleNodePointerUp = (e: React.PointerEvent<HTMLDivElement>) => {
    const drag = nodeDragRef.current;
    if (!drag) return;
    if (drag.moved) {
      setPast((prev) => [...prev.slice(-39), drag.snapshot]);
      setFuture([]);
      suppressClickRef.current = true;
      window.setTimeout(() => {
        suppressClickRef.current = false;
      }, 0);
    }
    nodeDragRef.current = null;
    setDraggingNodeId(null);
    try {
      e.currentTarget.releasePointerCapture(e.pointerId);
    } catch {
      // ignore
    }
  };

  const handleAutoLayout = (nextDir: LayoutDirection = direction) => {
    if (readOnly || !onChange) return;
    setDirection(nextDir);
    const laidOut = autoLayoutGraph(modelRef.current, nextDir);
    commitChange(laidOut);
    window.requestAnimationFrame(() => fitToView(laidOut, true));
  };

  const handleZoomStep = (delta: number) => {
    const rect = viewportRef.current?.getBoundingClientRect();
    const nextZoom = Math.max(0.22, Math.min(1.6, Number((zoom + delta).toFixed(2))));
    if (!rect) {
      setZoom(nextZoom);
      return;
    }
    const cx = rect.width / 2;
    const cy = rect.height / 2;
    const wx = (cx - pan.x) / zoom;
    const wy = (cy - pan.y) / zoom;
    triggerSmoothCamera();
    setZoom(nextZoom);
    setPan({ x: Math.round(cx - wx * nextZoom), y: Math.round(cy - wy * nextZoom) });
  };

  const filteredGroups = React.useMemo(() => {
    const kw = paletteQuery.trim().toLowerCase();
    if (!kw) return PALETTE_GROUPS;
    return PALETTE_GROUPS.map((g) => ({
      ...g,
      types: g.types.filter((t) => {
        const meta = NODE_TYPE_META[t];
        return (
          meta.label.toLowerCase().includes(kw) ||
          meta.description.toLowerCase().includes(kw)
        );
      }),
    })).filter((g) => g.types.length > 0);
  }, [paletteQuery]);

  const dotStep = Math.max(10, Math.round(22 * zoom));

  return (
    <div
      className={cn(
        'relative flex h-full min-h-[340px] flex-col overflow-hidden rounded-[10px] border border-border bg-card',
        className,
      )}
    >
      {/* 只读状态图例 */}
      {readOnly ? (
        <div className="absolute left-3 top-3 z-10 flex items-center gap-2 rounded-[8px] border border-border/80 bg-card/90 px-2.5 py-1.5 text-xs backdrop-blur-xs cf-wf-float">
          <Badge tone="success">已完成</Badge>
          <Badge tone="info">进行中</Badge>
          <Badge tone="neutral">未经过</Badge>
          <button
            type="button"
            onClick={() => fitToView(model, true)}
            className="ml-1 inline-flex cursor-pointer items-center gap-1 rounded-[5px] px-1.5 py-0.5 text-[11px] text-muted-foreground hover:bg-slate-100 hover:text-foreground"
          >
            <IconMaximize className="size-3" stroke={1.8} />
            <span>适应画面</span>
          </button>
        </div>
      ) : null}

      {/* 左侧浮动节点物料库（支持拖拽到画布任意空白位置，或点击添加） */}
      {!readOnly && paletteOpen ? (
        <aside
          data-slot="wf-palette"
          className="cf-wf-float cf-wf-pop absolute bottom-3 left-3 top-3 z-10 flex w-[216px] flex-col overflow-hidden rounded-[10px] border border-border/80 bg-card/96 backdrop-blur-sm"
        >
          <div className="flex h-10 shrink-0 items-center justify-between border-b border-border/70 px-3">
            <span className="text-xs font-semibold text-foreground">节点物料库</span>
            <button
              type="button"
              onClick={() => setPaletteOpen(false)}
              title="收起物料库"
              className="grid size-6 cursor-pointer place-items-center rounded-[5px] text-muted-foreground hover:bg-slate-100 hover:text-foreground"
            >
              <IconLayoutSidebarLeftCollapse className="size-3.5" stroke={1.75} />
            </button>
          </div>
          <div className="border-b border-border/60 px-2.5 py-2">
            <div className="relative">
              <IconSearch className="pointer-events-none absolute left-2 top-1/2 size-3.5 -translate-y-1/2 text-slate-400" stroke={1.75} />
              <input
                type="text"
                value={paletteQuery}
                onChange={(e) => setPaletteQuery(e.target.value)}
                placeholder="筛选节点或拖入画布…"
                className="h-7 w-full rounded-[6px] border border-input bg-slate-50/70 pl-7 pr-2 text-xs text-foreground outline-none placeholder:text-slate-400 focus:border-primary focus:bg-card"
              />
            </div>
          </div>
          <div className="flex-1 space-y-2.5 overflow-y-auto p-2">
            {filteredGroups.map((group) => (
              <div key={group.id} className="space-y-1">
                <div className="px-2 text-[10px] font-semibold tracking-wide text-muted-foreground">
                  {group.label}
                </div>
                {group.types.map((t) => {
                  const meta = NODE_TYPE_META[t];
                  const Icon = meta.icon;
                  return (
                    <button
                      key={t}
                      type="button"
                      title={`拖放到画布任意位置，或点击添加：${meta.description}`}
                      onPointerDown={(e) => startPalettePointer(e, t)}
                      onKeyDown={(e) => {
                        if (e.key === 'Enter' || e.key === ' ') {
                          e.preventDefault();
                          addNode(t);
                        }
                      }}
                      className="group flex w-full cursor-grab items-center gap-2 rounded-[7px] px-2 py-1.5 text-left text-xs text-foreground transition-colors hover:bg-slate-100 active:cursor-grabbing"
                    >
                      <span className={cn('grid size-6 shrink-0 place-items-center rounded-[6px]', meta.tileBg)}>
                        <Icon className="size-3.5" stroke={1.8} />
                      </span>
                      <span className="min-w-0 flex-1 truncate font-medium">{meta.label}</span>
                      <IconPlus className="size-3 shrink-0 text-slate-300 transition-colors group-hover:text-primary" stroke={2} />
                    </button>
                  );
                })}
              </div>
            ))}
          </div>
          <div className="border-t border-border/60 bg-slate-50/70 px-3 py-2 text-[11px] leading-relaxed text-muted-foreground">
            拖入画布自由放点，或从节点圆点拉线自由连接；按 <kbd className="rounded border border-border bg-card px-1 font-mono text-[10px]">Delete</kbd> 删选中项
          </div>
        </aside>
      ) : null}

      {/* 无限平移缩放点阵画布 */}
      <div
        ref={viewportRef}
        onWheel={handleWheel}
        onPointerDown={handleViewportPointerDown}
        onPointerMove={handleViewportPointerMove}
        onPointerUp={handleViewportPointerUp}
        onDoubleClick={(e) => {
          if (e.target === e.currentTarget) fitToView(model, true);
        }}
        onClick={(e) => {
          if (suppressClickRef.current) return;
          if (e.target === e.currentTarget) {
            onSelectNode?.(null);
            onSelectEdge?.(null);
            setQuickAddMenu(null);
          }
        }}
        style={{
          backgroundSize: `${dotStep}px ${dotStep}px`,
          backgroundPosition: `${pan.x}px ${pan.y}px`,
        }}
        className={cn(
          'cf-wf-vp relative flex-1 overflow-hidden select-none',
          smoothCamera && 'cf-wf-vp--smooth',
          panning
            ? 'cursor-grabbing'
            : tool === 'hand' || spaceDown
              ? 'cursor-grab'
              : wireState
                ? 'cursor-crosshair'
                : 'cursor-default',
        )}
      >
        {/* 画布世界坐标层 */}
        <div
          style={{
            transform: `translate3d(${pan.x}px, ${pan.y}px, 0) scale(${zoom})`,
            transformOrigin: '0 0',
          }}
          className={cn('pointer-events-none absolute left-0 top-0 h-0 w-0', smoothCamera && 'cf-wf-world--smooth')}
        >
          {/* SVG 连线与流光层 */}
          <svg
            width={1}
            height={1}
            className="pointer-events-none absolute left-0 top-0 overflow-visible"
          >
            <defs>
              <marker
                id="wf-arrow"
                viewBox="0 0 10 10"
                refX="8.5"
                refY="5"
                markerWidth="6.5"
                markerHeight="6.5"
                orient="auto-start-reverse"
              >
                <path d="M 0 1 L 10 5 L 0 9 z" fill="#94a3b8" />
              </marker>
              <marker
                id="wf-arrow-active"
                viewBox="0 0 10 10"
                refX="8.5"
                refY="5"
                markerWidth="6.5"
                markerHeight="6.5"
                orient="auto-start-reverse"
              >
                <path d="M 0 1 L 10 5 L 0 9 z" fill="#2563eb" />
              </marker>
              <marker
                id="wf-arrow-done"
                viewBox="0 0 10 10"
                refX="8.5"
                refY="5"
                markerWidth="6.5"
                markerHeight="6.5"
                orient="auto-start-reverse"
              >
                <path d="M 0 1 L 10 5 L 0 9 z" fill="#16a34a" />
              </marker>
            </defs>

            {model.edges.map((edge) => {
              const src = nodeById.get(edge.source);
              const tgt = nodeById.get(edge.target);
              if (!src || !tgt) return null;
              const isGateway = src.type === 'EXCLUSIVE_GATEWAY' || src.type === 'CONDITION';
              const portSlot: 'center' | 'yes' | 'no' = isGateway
                ? edge.isDefault
                  ? 'no'
                  : 'yes'
                : 'center';
              const fromPt = getPortPoint(src, 'out', direction, portSlot);
              const toPt = getPortPoint(tgt, 'in', direction);
              const { d } = buildEdgePath(fromPt, toPt, direction);

              const isSelected = edge.id === selectedEdgeId;
              const isBeamActive = runAnimation?.activeEdgeId === edge.id;
              const isCompleted =
                edge.status === 'completed' ||
                (completedSet.has(edge.source) &&
                  (completedSet.has(edge.target) || runAnimation?.activeNodeId === edge.target)) ||
                (highlightSet.has(edge.source) && highlightSet.has(edge.target));
              const srcAccent = (NODE_TYPE_META[src.type] ?? NODE_TYPE_META.APPROVAL).accentHex;

              return (
                <g key={edge.id} className="pointer-events-auto cursor-pointer">
                  <path
                    d={d}
                    fill="none"
                    stroke="transparent"
                    strokeWidth={14}
                    onClick={(e) => {
                      e.stopPropagation();
                      onSelectEdge?.(edge.id);
                      onSelectNode?.(null);
                      setQuickAddMenu(null);
                    }}
                  />
                  <path
                    d={d}
                    fill="none"
                    stroke={isSelected ? '#2563eb' : isCompleted ? '#16a34a' : '#94a3b8'}
                    strokeWidth={isSelected ? 2.4 : isCompleted ? 2 : 1.5}
                    markerEnd={
                      isSelected
                        ? 'url(#wf-arrow-active)'
                        : isCompleted
                          ? 'url(#wf-arrow-done)'
                          : 'url(#wf-arrow)'
                    }
                    className="transition-colors duration-150"
                    onClick={(e) => {
                      e.stopPropagation();
                      onSelectEdge?.(edge.id);
                      onSelectNode?.(null);
                      setQuickAddMenu(null);
                    }}
                  />
                  {isBeamActive ? <EdgeFlowBeam d={d} color={srcAccent} /> : null}
                </g>
              );
            })}

            {/* 拖拽连线时的实时虚线磁吸预览 */}
            {wireState ? (
              <path
                d={buildEdgePath(wireState.from, wireState.cursor, direction).d}
                fill="none"
                stroke="#2563eb"
                strokeWidth={2}
                strokeDasharray={wireState.snapTargetId ? undefined : '6 4'}
                markerEnd="url(#wf-arrow-active)"
              />
            ) : null}
          </svg>

          {/* 连线条件标签胶囊 */}
          {model.edges.map((edge) => {
            if (!edge.label && !edge.condition && !edge.isDefault) return null;
            const src = nodeById.get(edge.source);
            const tgt = nodeById.get(edge.target);
            if (!src || !tgt) return null;
            const isGateway = src.type === 'EXCLUSIVE_GATEWAY' || src.type === 'CONDITION';
            const portSlot: 'center' | 'yes' | 'no' = isGateway ? (edge.isDefault ? 'no' : 'yes') : 'center';
            const fromPt = getPortPoint(src, 'out', direction, portSlot);
            const toPt = getPortPoint(tgt, 'in', direction);
            const { midX, midY } = buildEdgePath(fromPt, toPt, direction);
            const isSelected = edge.id === selectedEdgeId;
            return (
              <button
                key={`tag_${edge.id}`}
                type="button"
                style={{ left: midX, top: midY }}
                onClick={(e) => {
                  e.stopPropagation();
                  onSelectEdge?.(edge.id);
                  onSelectNode?.(null);
                }}
                className={cn(
                  'pointer-events-auto absolute -translate-x-1/2 -translate-y-1/2 cursor-pointer whitespace-nowrap rounded-[5px] border px-1.5 py-0.5 text-[10px] font-medium shadow-xs transition-colors',
                  isSelected
                    ? 'border-primary bg-primary text-white'
                    : 'border-border bg-card text-slate-600 hover:border-primary/60 hover:text-primary',
                )}
              >
                {edge.label || (edge.isDefault ? '默认兜底' : edge.condition)}
              </button>
            );
          })}

          {/* 节点卡片层（ui-vault workflow-builder 精雕卡片 + 三重流光动效） */}
          {model.nodes.map((node) => {
            const meta = NODE_TYPE_META[node.type] ?? NODE_TYPE_META.APPROVAL;
            const Icon = meta.icon;
            const isSelected = node.id === selectedNodeId;
            const isRunningNode = runAnimation?.activeNodeId === node.id;
            const isArrived = runAnimation?.arrivedNodeId === node.id;
            const isDone = completedSet.has(node.id) || (node.status || '').toLowerCase() === 'completed' || (node.status || '').toLowerCase() === 'done';
            const isFailed = failedSet.has(node.id) || (node.status || '').toLowerCase() === 'rejected';
            const isActiveStatus = (node.status || '').toLowerCase() === 'active' || (node.status || '').toLowerCase() === 'running';
            const isHighlighted = highlightSet.has(node.id);
            const durationMs = runAnimation?.nodeDurations?.[node.id];

            const outEdges = model.edges.filter((e) => e.source === node.id);
            const isGateway = node.type === 'EXCLUSIVE_GATEWAY' || node.type === 'CONDITION';
            const wireTargetStatus: 'ready' | 'snap' | undefined =
              wireState && wireState.sourceId !== node.id && node.type !== 'START'
                ? wireState.snapTargetId === node.id
                  ? 'snap'
                  : 'ready'
                : undefined;

            const outPorts: Array<{ slot: 'center' | 'yes' | 'no'; label?: string; posStyle: React.CSSProperties }> =
              node.type === 'END'
                ? []
                : isGateway
                  ? direction === 'vertical'
                    ? [
                        { slot: 'yes', label: '条件', posStyle: { left: '30%', top: '100%' } },
                        { slot: 'no', label: '默认', posStyle: { left: '70%', top: '100%' } },
                      ]
                    : [
                        { slot: 'yes', label: '条件', posStyle: { left: '100%', top: '32%' } },
                        { slot: 'no', label: '默认', posStyle: { left: '100%', top: '68%' } },
                      ]
                  : direction === 'vertical'
                    ? [{ slot: 'center', posStyle: { left: '50%', top: '100%' } }]
                    : [{ slot: 'center', posStyle: { left: '100%', top: '50%' } }];

            return (
              <div
                key={node.id}
                data-node-id={node.id}
                data-selected={isSelected ? 'true' : undefined}
                data-wire={wireTargetStatus}
                style={{
                  left: node.x,
                  top: node.y,
                  width: NODE_W,
                  height: NODE_H,
                  ['--wf-kind-color' as string]: meta.accentHex,
                }}
                onPointerDown={(e) => handleNodePointerDown(e, node)}
                onPointerMove={handleNodePointerMove}
                onPointerUp={handleNodePointerUp}
                onPointerCancel={handleNodePointerUp}
                onClick={(e) => {
                  e.stopPropagation();
                  if (suppressClickRef.current) return;
                  setQuickAddMenu(null);
                  onSelectNode?.(node.id);
                  onSelectEdge?.(null);
                }}
                className={cn(
                  'cf-wf-node-card pointer-events-auto absolute flex flex-col justify-between rounded-[10px] bg-card p-2.5',
                  readOnly ? 'cursor-pointer' : draggingNodeId === node.id ? 'z-20 cursor-grabbing' : 'cursor-grab',
                  isHighlighted && !isRunningNode && !isDone && 'ring-2 ring-indigo-500/60',
                  isActiveStatus && 'ring-2 ring-primary/60',
                  isFailed && 'ring-2 ring-rose-500',
                )}
              >
                {/* 左上方类型微胶囊 */}
                <span
                  className={cn(
                    'pointer-events-none absolute -top-6 left-0 rounded-[5px] px-1.5 py-0.5 text-[10px] font-medium leading-4',
                    meta.pillClass,
                  )}
                >
                  {meta.groupLabel}
                </span>

                {/* 到达径向光晕 */}
                {isArrived ? <span className="cf-wf-arrive" aria-hidden /> : null}

                {/* 试跑中三层流光描边 */}
                {isRunningNode ? (
                  <svg className="cf-wf-trace" viewBox={`0 0 ${NODE_W} ${NODE_H}`} aria-hidden>
                    <g className="cf-wf-trace__glow">
                      {[1, 2, 3].map((seg) => (
                        <path
                          key={`g-${seg}`}
                          className={`cf-wf-trace__seg cf-wf-trace__seg--${seg}`}
                          d={NODE_TRACE_PATH}
                          pathLength={1}
                          strokeWidth={4}
                          strokeOpacity={0.22}
                        />
                      ))}
                    </g>
                    {[1, 2, 3].map((seg) => (
                      <path
                        key={`l-${seg}`}
                        className={`cf-wf-trace__seg cf-wf-trace__seg--${seg}`}
                        d={NODE_TRACE_PATH}
                        pathLength={1}
                        strokeWidth={1.6}
                      />
                    ))}
                  </svg>
                ) : null}

                {/* 头部：图标块 + 标题 + 状态微徽章 */}
                <div className="flex items-center gap-2">
                  <span className={cn('grid size-6 shrink-0 place-items-center rounded-[7px]', meta.tileBg)}>
                    <Icon className="size-3.5" stroke={1.85} />
                  </span>
                  <span className="min-w-0 flex-1 truncate text-[13px] font-semibold text-foreground">
                    {node.title}
                  </span>
                  {isRunningNode ? (
                    <span className="inline-flex shrink-0 items-center gap-1 rounded-[5px] bg-blue-50 px-1.5 py-0.5 text-[10px] font-medium text-blue-600">
                      <span className="size-1.5 animate-pulse rounded-full bg-blue-600" />
                      运行中
                    </span>
                  ) : isFailed ? (
                    <span className="inline-flex shrink-0 items-center gap-0.5 rounded-[5px] bg-rose-50 px-1.5 py-0.5 text-[10px] font-medium text-rose-600">
                      异常
                    </span>
                  ) : isDone ? (
                    <span className="inline-flex shrink-0 items-center gap-0.5 rounded-[5px] bg-emerald-50 px-1.5 py-0.5 text-[10px] font-medium text-emerald-600 tabular-nums">
                      <IconCheck className="size-3" stroke={2.4} />
                      {durationMs ? `${durationMs}ms` : '通过'}
                    </span>
                  ) : null}
                </div>

                {/* 底部信息摘要槽 */}
                <div className="mt-1.5 flex items-center justify-between rounded-[6px] bg-slate-50/90 px-2 py-1 text-[11px] text-slate-600 dark:bg-slate-800/60 dark:text-slate-300">
                  <span className="truncate">{summarizeNodeProps(node, outEdges.length)}</span>
                </div>

                {/* 入端口（顶部居中或左侧居中） */}
                {node.type !== 'START' ? (
                  <span
                    aria-hidden
                    style={
                      direction === 'vertical'
                        ? { left: '50%', top: 0 }
                        : { left: 0, top: '50%' }
                    }
                    className={cn(
                      'pointer-events-none absolute size-2.5 -translate-x-1/2 -translate-y-1/2 rounded-full border bg-card transition-all',
                      isArrived && 'cf-wf-port--arrived',
                      wireTargetStatus === 'snap'
                        ? 'scale-150 border-primary bg-primary shadow-[0_0_0_4px_rgba(37,99,235,0.2)]'
                        : wireTargetStatus === 'ready'
                          ? 'scale-125 border-primary bg-blue-100'
                          : 'border-slate-300',
                    )}
                  />
                ) : null}

                {/* 出端口：支持按住直接磁吸拉线，空闲时附带快捷 + 按钮 */}
                {outPorts.map((port) => {
                  const hasEdgeOnPort = isGateway
                    ? outEdges.some((e) => (port.slot === 'no' ? Boolean(e.isDefault) : !e.isDefault))
                    : outEdges.length > 0;
                  return (
                    <div key={port.slot} style={port.posStyle} className="absolute h-0 w-0">
                      <button
                        type="button"
                        disabled={readOnly}
                        title={readOnly ? undefined : '按住向右/下方拖动即可连线到任意节点'}
                        onPointerDown={(e) => {
                          if (readOnly || e.button !== 0) return;
                          e.stopPropagation();
                          setQuickAddMenu(null);
                          const fromPt = getPortPoint(node, 'out', direction, port.slot);
                          setWireState({
                            sourceId: node.id,
                            portSlot: port.slot,
                            from: fromPt,
                            cursor: fromPt,
                            snapTargetId: null,
                          });
                        }}
                        className={cn(
                          'absolute left-0 top-0 size-3 -translate-x-1/2 -translate-y-1/2 rounded-full border-2 border-slate-300 bg-card transition-transform',
                          !readOnly && 'cursor-crosshair hover:scale-135 hover:border-primary hover:bg-primary/15',
                        )}
                      />
                      {port.label ? (
                        <span className="pointer-events-none absolute left-2 top-1 whitespace-nowrap text-[10px] font-medium text-slate-400">
                          {port.label}
                        </span>
                      ) : null}
                      {!readOnly && !hasEdgeOnPort && !wireState ? (
                        <button
                          type="button"
                          title="快捷插入下游节点"
                          onPointerDown={(e) => e.stopPropagation()}
                          onClick={(e) => {
                            e.stopPropagation();
                            const fromPt = getPortPoint(node, 'out', direction, port.slot);
                            setQuickAddMenu({
                              sourceId: node.id,
                              portSlot: port.slot,
                              worldX: fromPt.x,
                              worldY: fromPt.y + (direction === 'vertical' ? 28 : 0),
                            });
                          }}
                          style={
                            direction === 'vertical'
                              ? { left: 0, top: 18 }
                              : { left: 18, top: 0 }
                          }
                          className="absolute grid size-5 -translate-x-1/2 -translate-y-1/2 cursor-pointer place-items-center rounded-full bg-primary text-white shadow-xs transition-transform hover:scale-110"
                        >
                          <IconPlus className="size-3" stroke={2.4} />
                        </button>
                      ) : null}
                    </div>
                  );
                })}
              </div>
            );
          })}

          {/* 出端口快捷插入浮层 */}
          {quickAddMenu ? (
            <div
              style={{ left: quickAddMenu.worldX, top: quickAddMenu.worldY }}
              onPointerDown={(e) => e.stopPropagation()}
              onClick={(e) => e.stopPropagation()}
              className="cf-wf-float cf-wf-pop pointer-events-auto absolute z-30 w-52 -translate-x-1/2 rounded-[10px] border border-border bg-card p-1.5"
            >
              <div className="flex items-center justify-between px-2 py-1 text-[11px] font-semibold text-muted-foreground">
                <span>接入下游节点</span>
                <button
                  type="button"
                  onClick={() => setQuickAddMenu(null)}
                  className="cursor-pointer text-slate-400 hover:text-foreground"
                >
                  <IconX className="size-3" />
                </button>
              </div>
              <div className="max-h-60 space-y-0.5 overflow-y-auto">
                {PALETTE_GROUPS.flatMap((g) => g.types).map((t) => {
                  const meta = NODE_TYPE_META[t];
                  const Icon = meta.icon;
                  return (
                    <button
                      key={t}
                      type="button"
                      onClick={() => {
                        addNode(t, {
                          connectFromId: quickAddMenu.sourceId,
                          portSlot: quickAddMenu.portSlot,
                        });
                        setQuickAddMenu(null);
                      }}
                      className="flex w-full cursor-pointer items-center gap-2 rounded-[6px] px-2 py-1.5 text-left text-xs text-foreground hover:bg-slate-100"
                    >
                      <span className={cn('grid size-5 place-items-center rounded-[5px]', meta.tileBg)}>
                        <Icon className="size-3" stroke={1.85} />
                      </span>
                      <span>{meta.label}</span>
                    </button>
                  );
                })}
              </div>
            </div>
          ) : null}
        </div>
      </div>

      {/* 左侧物料库拖出时的真实微缩卡片幽灵预览 */}
      {paletteDrag?.active ? (
        (() => {
          const meta = NODE_TYPE_META[paletteDrag.type] ?? NODE_TYPE_META.APPROVAL;
          const Icon = meta.icon;
          return (
            <div
              style={{
                left: paletteDrag.clientX,
                top: paletteDrag.clientY,
                width: NODE_W * Math.min(1, zoom),
                height: NODE_H * Math.min(1, zoom),
              }}
              className={cn(
                'pointer-events-none fixed z-50 -translate-x-1/2 -translate-y-1/2 rounded-[10px] border-2 border-primary bg-card/95 p-2.5 shadow-xl transition-opacity',
                paletteDrag.overCanvas ? 'opacity-95' : 'opacity-45',
              )}
            >
              <div className="flex items-center gap-2">
                <span className={cn('grid size-6 place-items-center rounded-[7px]', meta.tileBg)}>
                  <Icon className="size-3.5" stroke={1.85} />
                </span>
                <span className="truncate text-xs font-semibold text-foreground">{meta.label}</span>
              </div>
              <div className="mt-1.5 truncate rounded-[6px] bg-slate-50 px-2 py-1 text-[10px] text-slate-500">
                松开鼠标放到此处
              </div>
            </div>
          );
        })()
      ) : null}

      {/* 底部居中悬浮控制坞（ui-vault Floating Dock） */}
      {!readOnly ? (
        <div
          style={{
            left: `calc(50% + ${((paletteOpen ? 228 : 0) - rightPanelWidth) / 2}px)`,
          }}
          className="cf-wf-float absolute bottom-3.5 z-20 flex -translate-x-1/2 items-center gap-1 rounded-[11px] border border-border/80 bg-card/95 px-2 py-1.5 backdrop-blur-md transition-[left] duration-200"
        >
          <button
            type="button"
            onClick={() => setPaletteOpen((v) => !v)}
            title={paletteOpen ? '收起节点物料库' : '展开节点物料库'}
            className={cn(
              'grid size-7 cursor-pointer place-items-center rounded-[7px] transition-colors',
              paletteOpen ? 'bg-blue-50 text-primary' : 'text-muted-foreground hover:bg-slate-100 hover:text-foreground',
            )}
          >
            {paletteOpen ? (
              <IconLayoutSidebarLeftCollapse className="size-4" stroke={1.75} />
            ) : (
              <IconLayoutSidebarLeftExpand className="size-4" stroke={1.75} />
            )}
          </button>

          <span className="mx-0.5 h-4 w-px bg-border" />

          <button
            type="button"
            onClick={() => setTool('select')}
            title="选择与拖拽节点 (V)"
            className={cn(
              'grid size-7 cursor-pointer place-items-center rounded-[7px] transition-colors',
              tool === 'select' ? 'bg-slate-100 text-foreground' : 'text-muted-foreground hover:bg-slate-100',
            )}
          >
            <IconPointer className="size-3.5" stroke={1.8} />
          </button>
          <button
            type="button"
            onClick={() => setTool('hand')}
            title="平移画布 (H / 按住空格)"
            className={cn(
              'grid size-7 cursor-pointer place-items-center rounded-[7px] transition-colors',
              tool === 'hand' ? 'bg-slate-100 text-foreground' : 'text-muted-foreground hover:bg-slate-100',
            )}
          >
            <IconHandStop className="size-3.5" stroke={1.8} />
          </button>

          <span className="mx-0.5 h-4 w-px bg-border" />

          <button
            type="button"
            disabled={past.length === 0}
            onClick={undo}
            title="撤销 (Ctrl+Z)"
            className="grid size-7 cursor-pointer place-items-center rounded-[7px] text-muted-foreground hover:bg-slate-100 hover:text-foreground disabled:cursor-not-allowed disabled:opacity-35"
          >
            <IconArrowBackUp className="size-3.5" stroke={1.8} />
          </button>
          <button
            type="button"
            disabled={future.length === 0}
            onClick={redo}
            title="重做 (Ctrl+Y)"
            className="grid size-7 cursor-pointer place-items-center rounded-[7px] text-muted-foreground hover:bg-slate-100 hover:text-foreground disabled:cursor-not-allowed disabled:opacity-35"
          >
            <IconArrowForwardUp className="size-3.5" stroke={1.8} />
          </button>

          <span className="mx-0.5 h-4 w-px bg-border" />

          <button
            type="button"
            onClick={() => handleAutoLayout(direction)}
            title="智能层级自动排版并居中"
            className="inline-flex h-7 cursor-pointer items-center gap-1 rounded-[7px] px-2 text-xs font-medium text-foreground hover:bg-slate-100"
          >
            <IconLayoutGrid className="size-3.5 text-muted-foreground" stroke={1.8} />
            <span>自动排版</span>
          </button>
          <button
            type="button"
            onClick={() => handleAutoLayout(direction === 'vertical' ? 'horizontal' : 'vertical')}
            title={direction === 'vertical' ? '切换为横向流程图' : '切换为竖向流程图'}
            className="grid size-7 cursor-pointer place-items-center rounded-[7px] text-muted-foreground hover:bg-slate-100 hover:text-foreground"
          >
            {direction === 'vertical' ? (
              <IconLayoutColumns className="size-3.5" stroke={1.8} />
            ) : (
              <IconLayoutRows className="size-3.5" stroke={1.8} />
            )}
          </button>
          <button
            type="button"
            onClick={() => fitToView(model, true)}
            title="适应画布（自动缩放居中完整展示全部节点）"
            className="inline-flex h-7 cursor-pointer items-center gap-1 rounded-[7px] px-2 text-xs font-medium text-foreground hover:bg-slate-100"
          >
            <IconMaximize className="size-3.5 text-muted-foreground" stroke={1.8} />
            <span>适应画布</span>
          </button>

          <span className="mx-0.5 h-4 w-px bg-border" />

          <button
            type="button"
            onClick={() => handleZoomStep(-0.12)}
            title="缩小画布"
            className="grid size-7 cursor-pointer place-items-center rounded-[7px] text-muted-foreground hover:bg-slate-100 hover:text-foreground"
          >
            <IconZoomOut className="size-3.5" stroke={1.8} />
          </button>
          <button
            type="button"
            onClick={() => {
              triggerSmoothCamera();
              setZoom(1);
            }}
            title="重置为 100%"
            className="h-7 min-w-[44px] cursor-pointer rounded-[7px] px-1 text-center text-[11px] font-medium text-muted-foreground tabular-nums hover:bg-slate-100 hover:text-foreground"
          >
            {Math.round(zoom * 100)}%
          </button>
          <button
            type="button"
            onClick={() => handleZoomStep(0.12)}
            title="放大画布"
            className="grid size-7 cursor-pointer place-items-center rounded-[7px] text-muted-foreground hover:bg-slate-100 hover:text-foreground"
          >
            <IconZoomIn className="size-3.5" stroke={1.8} />
          </button>

          <span className="mx-0.5 h-4 w-px bg-border" />

          <button
            type="button"
            disabled={!selectedNodeId && !selectedEdgeId}
            onClick={deleteSelected}
            title="删除当前选中的节点或连线 (Delete)"
            className="grid size-7 cursor-pointer place-items-center rounded-[7px] text-rose-500 hover:bg-rose-50 disabled:cursor-not-allowed disabled:opacity-35"
          >
            <IconTrash className="size-3.5" stroke={1.8} />
          </button>

          {onRunSimulation ? (
            <>
              <span className="mx-0.5 h-4 w-px bg-border" />
              {runAnimation?.running ? (
                <button
                  type="button"
                  onClick={onStopSimulation}
                  className="inline-flex h-7 cursor-pointer items-center gap-1 rounded-[7px] bg-rose-600 px-2.5 text-xs font-medium text-white shadow-xs hover:bg-rose-700"
                >
                  <IconPlayerStop className="size-3.5" stroke={2} />
                  <span>停止试跑</span>
                </button>
              ) : (
                <button
                  type="button"
                  onClick={onRunSimulation}
                  className="inline-flex h-7 cursor-pointer items-center gap-1 rounded-[7px] bg-primary px-2.5 text-xs font-medium text-white shadow-xs transition-all hover:brightness-105 active:scale-98"
                >
                  <IconPlayerPlay className="size-3.5" stroke={2} />
                  <span>流光试跑</span>
                </button>
              )}
            </>
          ) : null}
        </div>
      ) : null}
    </div>
  );
}

export default ProcessGraphCanvas;
