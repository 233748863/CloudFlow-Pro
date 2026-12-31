import type {
  ConditionRule,
  WorkflowEdgeDef,
  WorkflowGraphDsl,
  WorkflowNodeDef,
  WorkflowNodeType,
} from '@/services/workflow/types';
import type { DecisionRuleColumn, DecisionTableRow } from '@/components/ui/decision-table';

export interface NodeTypeMeta {
  type: WorkflowNodeType;
  label: string;
  shortDesc: string;
  group: 'HUMAN' | 'GATEWAY' | 'AUTOMATION' | 'BOUNDARY';
  toneClass: string;
}

export const NODE_TYPE_METAS: NodeTypeMeta[] = [
  { type: 'START', label: '开始节点', shortDesc: '流程发起起点', group: 'BOUNDARY', toneClass: 'border-emerald-500/40 bg-emerald-500/10 text-emerald-700 dark:text-emerald-400' },
  { type: 'APPROVAL', label: '审批节点', shortDesc: '单人/或签/会签/比例/顺序/权重', group: 'HUMAN', toneClass: 'border-blue-500/40 bg-blue-500/10 text-blue-700 dark:text-blue-400' },
  { type: 'HANDLING', label: '经办办理', shortDesc: '财务打款/盖章/归档等办理任务', group: 'HUMAN', toneClass: 'border-indigo-500/40 bg-indigo-500/10 text-indigo-700 dark:text-indigo-400' },
  { type: 'CC', label: '抄送节点', shortDesc: '自动知会相关人员并记录已读', group: 'HUMAN', toneClass: 'border-cyan-500/40 bg-cyan-500/10 text-cyan-700 dark:text-cyan-400' },
  { type: 'EXCLUSIVE_GATEWAY', label: '排他条件网关', shortDesc: '按优先级命中首个条件分支', group: 'GATEWAY', toneClass: 'border-amber-500/40 bg-amber-500/10 text-amber-700 dark:text-amber-400' },
  { type: 'PARALLEL_GATEWAY', label: '并行网关', shortDesc: '同时拆出多条并行流并汇聚', group: 'GATEWAY', toneClass: 'border-amber-500/40 bg-amber-500/10 text-amber-700 dark:text-amber-400' },
  { type: 'INCLUSIVE_GATEWAY', label: '包容网关', shortDesc: '同时激活所有命中的条件分支', group: 'GATEWAY', toneClass: 'border-amber-500/40 bg-amber-500/10 text-amber-700 dark:text-amber-400' },
  { type: 'TIMER', label: '定时等待', shortDesc: '按延时/工作日历/指定日期唤醒', group: 'AUTOMATION', toneClass: 'border-violet-500/40 bg-violet-500/10 text-violet-700 dark:text-violet-400' },
  { type: 'HTTP_TRIGGER', label: 'HTTP 触发器', shortDesc: '调用外部接口（密钥别名隔离）', group: 'AUTOMATION', toneClass: 'border-violet-500/40 bg-violet-500/10 text-violet-700 dark:text-violet-400' },
  { type: 'SCRIPT', label: '安全脚本', shortDesc: 'Groovy 白名单沙箱计算赋值', group: 'AUTOMATION', toneClass: 'border-violet-500/40 bg-violet-500/10 text-violet-700 dark:text-violet-400' },
  { type: 'SUB_PROCESS', label: '子流程', shortDesc: '同步/异步拉起已发布子流程', group: 'AUTOMATION', toneClass: 'border-violet-500/40 bg-violet-500/10 text-violet-700 dark:text-violet-400' },
  { type: 'NOTIFICATION', label: '通知与群推送', shortDesc: '企微/钉钉/飞书机器人与邮件推送', group: 'AUTOMATION', toneClass: 'border-teal-500/40 bg-teal-500/10 text-teal-700 dark:text-teal-400' },
  { type: 'END', label: '结束节点', shortDesc: '流程完结并触发 Outbox 回调', group: 'BOUNDARY', toneClass: 'border-neutral-500/40 bg-muted text-foreground' },
];

export const NODE_META_MAP: Record<WorkflowNodeType, NodeTypeMeta> = NODE_TYPE_METAS.reduce(
  (acc, item) => {
    acc[item.type] = item;
    return acc;
  },
  {} as Record<WorkflowNodeType, NodeTypeMeta>,
);

export function genId(prefix: string): string {
  return `${prefix}_${Math.random().toString(36).slice(2, 8)}`;
}

export function createNode(type: WorkflowNodeType, x = 360, y = 200): WorkflowNodeDef {
  const meta = NODE_META_MAP[type];
  const base: WorkflowNodeDef = {
    id: genId(type.toLowerCase()),
    type,
    title: meta.label,
    position: { x, y },
    config: {},
  };

  if (type === 'APPROVAL') {
    base.config = {
      approverSource: 'DEPT_MANAGER',
      signMode: 'SINGLE',
      passPercent: 100,
      emptyAssigneePolicy: 'BLOCK',
      selfApprovalPolicy: 'ALLOW',
      verification: { requireSignature: false, allowReuseSignature: true, secondaryAuth: 'NONE' },
      actions: {
        allowReject: true,
        rejectStrategies: ['TO_INITIATOR', 'TO_PREVIOUS_NODE', 'TO_SPECIFIED_NODE', 'RETURN_TO_CURRENT', 'TERMINATE'],
        recalculateOnRoutingFieldChange: true,
        allowTransfer: true,
        allowConsult: true,
        allowAddSign: true,
        allowRemoveSign: true,
        commentRequiredOnApprove: false,
        commentRequiredOnReject: true,
      },
      sla: { enabled: false, durationMinutes: 1440, calendarMode: 'NATURAL', timeoutAction: 'NOTIFY' },
    };
  } else if (type === 'HANDLING') {
    base.config = {
      handlerSource: 'SPECIFIED_USERS',
      requiredFields: [],
      voucherHint: '请上传办理回单或凭证',
      allowReturnForSupplement: true,
      requireSignature: false,
      sla: { enabled: false, durationMinutes: 1440, calendarMode: 'WORKDAY', timeoutAction: 'NOTIFY' },
    };
  } else if (type === 'CC') {
    base.config = { approverSource: 'SPECIFIED_USERS', allowInitiatorExtraCc: false };
  } else if (type === 'EXCLUSIVE_GATEWAY' || type === 'PARALLEL_GATEWAY' || type === 'INCLUSIVE_GATEWAY') {
    base.config = { joinStrategy: 'ALL' };
  } else if (type === 'TIMER') {
    base.config = { timerMode: 'RELATIVE', delayMinutes: 60, timerCalendarMode: 'NATURAL' };
  } else if (type === 'HTTP_TRIGGER') {
    base.config = { httpMethod: 'POST', execMode: 'ASYNC', timeoutMs: 5000, failurePolicy: 'TO_DLQ', headers: {} };
  } else if (type === 'SCRIPT') {
    base.config = { scriptLang: 'GROOVY', scriptBody: '// 返回结果自动写入输出变量\nreturn true', outputVariable: 'scriptResult' };
  } else if (type === 'SUB_PROCESS') {
    base.config = { subProcessMode: 'SYNC', inputMapping: {}, outputMapping: {} };
  } else if (type === 'NOTIFICATION') {
    base.config = {
      channels: ['IN_APP'],
      triggerTiming: 'ON_PASS',
      templateTitle: '{{process.title}} 流转通知',
      templateMarkdown: '申请人 **{{starter.name}}** 提交的「{{process.title}}」已流转至本节点。',
    };
  }
  return base;
}

export function createDefaultGraph(): WorkflowGraphDsl {
  const start: WorkflowNodeDef = { id: 'node_start', type: 'START', title: '发起申请', position: { x: 360, y: 40 }, config: {} };
  const approve: WorkflowNodeDef = {
    ...createNode('APPROVAL', 360, 180),
    id: 'node_approve_1',
    title: '部门主管审批',
  };
  const end: WorkflowNodeDef = { id: 'node_end', type: 'END', title: '审批结束', position: { x: 360, y: 340 }, config: {} };
  return {
    schemaVersion: 2,
    preferredMode: 'SIMPLE',
    layoutDirection: 'TB',
    nodes: [start, approve, end],
    edges: [
      { id: 'edge_1', source: start.id, target: approve.id, priority: 1 },
      { id: 'edge_2', source: approve.id, target: end.id, priority: 1 },
    ],
    settings: {
      titleTemplate: '{starterName}-{processName}-{date}',
      dedupMode: 'NONE',
      duplicateGuard: {
        enabled: false,
        mode: 'UNIQUE_FIELDS',
        uniqueFields: [],
        scopeStatuses: ['RUNNING', 'PASSED', 'AUTO_PASSED'],
        conflictMessage: '已存在冲突的同类申请，请勿重复提交',
      },
      allowInitiatorWithdraw: true,
      allowApproverRecall: false,
      allowUrgentUrge: true,
      urgeCooldownMinutes: 60,
    },
  };
}

export function insertNodeOnEdge(
  graph: WorkflowGraphDsl,
  edgeId: string,
  nodeType: WorkflowNodeType,
): { graph: WorkflowGraphDsl; newNode: WorkflowNodeDef } {
  const edge = graph.edges.find((e) => e.id === edgeId);
  if (!edge) return { graph, newNode: createNode(nodeType) };

  const sourceNode = graph.nodes.find((n) => n.id === edge.source);
  const targetNode = graph.nodes.find((n) => n.id === edge.target);
  const midX = ((sourceNode?.position.x ?? 360) + (targetNode?.position.x ?? 360)) / 2;
  const midY = ((sourceNode?.position.y ?? 100) + (targetNode?.position.y ?? 260)) / 2;
  const newNode = createNode(nodeType, midX, midY);

  const isGateway =
    nodeType === 'EXCLUSIVE_GATEWAY' || nodeType === 'PARALLEL_GATEWAY' || nodeType === 'INCLUSIVE_GATEWAY';

  const nextEdges = graph.edges.filter((e) => e.id !== edgeId);
  nextEdges.push({
    ...edge,
    id: genId('edge'),
    target: newNode.id,
  });

  if (isGateway) {
    // 网关默认生成两条对称分支：分支 1 + 默认兜底分支
    const branchNode = createNode('APPROVAL', midX - 180, midY + 130);
    branchNode.title = nodeType === 'PARALLEL_GATEWAY' ? '并行审批 A' : '条件分支审批';
    nextEdges.push(
      {
        id: genId('edge'),
        source: newNode.id,
        target: branchNode.id,
        label: nodeType === 'PARALLEL_GATEWAY' ? '并行分支 1' : '条件分支 1',
        priority: 1,
        isDefault: false,
        conditionGroup: { logic: 'AND', rules: [] },
      },
      { id: genId('edge'), source: branchNode.id, target: edge.target, priority: 1 },
      {
        id: genId('edge'),
        source: newNode.id,
        target: edge.target,
        label: nodeType === 'PARALLEL_GATEWAY' ? '并行分支 2' : '默认分支',
        priority: 99,
        isDefault: nodeType !== 'PARALLEL_GATEWAY',
      },
    );
    return {
      newNode,
      graph: autoLayoutGraph({
        ...graph,
        nodes: [...graph.nodes, newNode, branchNode],
        edges: nextEdges,
      }),
    };
  }

  nextEdges.push({
    id: genId('edge'),
    source: newNode.id,
    target: edge.target,
    priority: 1,
  });

  return {
    newNode,
    graph: autoLayoutGraph({
      ...graph,
      nodes: [...graph.nodes, newNode],
      edges: nextEdges,
    }),
  };
}

export function deleteNodeAndRelink(graph: WorkflowGraphDsl, nodeId: string): WorkflowGraphDsl {
  const node = graph.nodes.find((n) => n.id === nodeId);
  if (!node || node.type === 'START' || node.type === 'END') return graph;

  const incoming = graph.edges.filter((e) => e.target === nodeId);
  const outgoing = graph.edges.filter((e) => e.source === nodeId);
  const remaining = graph.edges.filter((e) => e.source !== nodeId && e.target !== nodeId);

  if (incoming.length === 1 && outgoing.length === 1) {
    remaining.push({
      ...incoming[0],
      id: genId('edge'),
      target: outgoing[0].target,
    });
  } else if (incoming.length > 0 && outgoing.length === 1) {
    for (const inc of incoming) {
      remaining.push({ ...inc, id: genId('edge'), target: outgoing[0].target });
    }
  } else if (incoming.length === 1 && outgoing.length > 1) {
    const fallbackTarget = outgoing.find((e) => e.isDefault)?.target ?? outgoing[0].target;
    remaining.push({ ...incoming[0], id: genId('edge'), target: fallbackTarget });
  }

  return autoLayoutGraph({
    ...graph,
    nodes: graph.nodes.filter((n) => n.id !== nodeId),
    edges: remaining,
  });
}

export function autoLayoutGraph(graph: WorkflowGraphDsl): WorkflowGraphDsl {
  const start = graph.nodes.find((n) => n.type === 'START') ?? graph.nodes[0];
  if (!start) return graph;

  const depthMap = new Map<string, number>();
  const queue: Array<{ id: string; depth: number }> = [{ id: start.id, depth: 0 }];
  while (queue.length > 0) {
    const cur = queue.shift()!;
    const prev = depthMap.get(cur.id);
    if (prev !== undefined && prev >= cur.depth) continue;
    if (cur.depth > graph.nodes.length + 2) continue;
    depthMap.set(cur.id, cur.depth);
    const outs = graph.edges.filter((e) => e.source === cur.id);
    for (const e of outs) {
      queue.push({ id: e.target, depth: cur.depth + 1 });
    }
  }

  const levels = new Map<number, WorkflowNodeDef[]>();
  for (const node of graph.nodes) {
    const d = depthMap.get(node.id) ?? 0;
    const arr = levels.get(d) ?? [];
    arr.push(node);
    levels.set(d, arr);
  }

  const posMap = new Map<string, { x: number; y: number }>();
  levels.forEach((nodesInLevel, depth) => {
    const spacing = 260;
    const totalWidth = (nodesInLevel.length - 1) * spacing;
    const startX = 360 - totalWidth / 2;
    nodesInLevel.forEach((node, idx) => {
      posMap.set(node.id, { x: Math.round(startX + idx * spacing), y: 40 + depth * 145 });
    });
  });

  return {
    ...graph,
    nodes: graph.nodes.map((n) => ({
      ...n,
      position: posMap.get(n.id) ?? n.position,
    })),
  };
}

export function checkSimpleModeCompatible(graph: WorkflowGraphDsl): { compatible: boolean; reason?: string } {
  // 检查是否存在回环（简单模式不支持有环拓扑）
  const adj = new Map<string, string[]>();
  for (const e of graph.edges) {
    const list = adj.get(e.source) ?? [];
    list.push(e.target);
    adj.set(e.source, list);
  }
  const visiting = new Set<string>();
  const visited = new Set<string>();
  const hasCycle = (id: string): boolean => {
    if (visiting.has(id)) return true;
    if (visited.has(id)) return false;
    visiting.add(id);
    for (const next of adj.get(id) ?? []) {
      if (hasCycle(next)) return true;
    }
    visiting.delete(id);
    visited.add(id);
    return false;
  };
  for (const n of graph.nodes) {
    if (hasCycle(n.id)) {
      return { compatible: false, reason: '专业画布包含回环跳转连线，请继续在专业画布模式下编辑' };
    }
  }
  return { compatible: true };
}

const OP_LABELS: Record<string, string> = {
  EQ: '=',
  NEQ: '≠',
  GT: '>',
  GTE: '≥',
  LT: '<',
  LTE: '≤',
  IN: '属于',
  CONTAINS: '包含',
  IS_EMPTY: '为空',
  NOT_EMPTY: '非空',
};

function evalConditionRule(rule: ConditionRule, inputs: Record<string, string>): boolean {
  const raw = inputs[rule.field];
  if (rule.operator === 'IS_EMPTY') return !raw || raw.trim() === '';
  if (rule.operator === 'NOT_EMPTY') return Boolean(raw && raw.trim() !== '');
  if (raw === undefined || raw.trim() === '') return false;

  const target = String(rule.value ?? '');
  const lNum = Number(raw);
  const rNum = Number(target);
  const bothNum = Number.isFinite(lNum) && Number.isFinite(rNum) && target !== '';

  switch (rule.operator) {
    case 'EQ':
      return bothNum ? lNum === rNum : raw === target;
    case 'NEQ':
      return bothNum ? lNum !== rNum : raw !== target;
    case 'GT':
      return bothNum ? lNum > rNum : raw > target;
    case 'GTE':
      return bothNum ? lNum >= rNum : raw >= target;
    case 'LT':
      return bothNum ? lNum < rNum : raw < target;
    case 'LTE':
      return bothNum ? lNum <= rNum : raw <= target;
    case 'CONTAINS':
      return raw.includes(target);
    case 'IN':
      return target.split(',').map((s) => s.trim()).includes(raw);
    default:
      return false;
  }
}

export function buildDecisionTableData(
  graph: WorkflowGraphDsl,
  fieldLabelMap: Record<string, string>,
): { columns: DecisionRuleColumn[]; rows: DecisionTableRow[] } {
  const nodeMap = new Map(graph.nodes.map((n) => [n.id, n]));
  const gateways = graph.nodes.filter(
    (n) => n.type === 'EXCLUSIVE_GATEWAY' || n.type === 'INCLUSIVE_GATEWAY',
  );
  const fieldKeys = new Set<string>();
  const rows: DecisionTableRow[] = [];

  for (const gw of gateways) {
    const outEdges = graph.edges
      .filter((e) => e.source === gw.id)
      .sort((a, b) => (a.priority ?? 1) - (b.priority ?? 1));
    for (const edge of outEdges) {
      const rules = edge.conditionGroup?.rules ?? [];
      const conditions: Record<string, string> = {};
      for (const r of rules) {
        if (!r.field) continue;
        fieldKeys.add(r.field);
        conditions[r.field] = `${OP_LABELS[r.operator] ?? r.operator} ${String(r.value ?? '')}`.trim();
      }
      const logic = edge.conditionGroup?.logic ?? 'AND';
      rows.push({
        id: edge.id,
        gatewayTitle: gw.title,
        edgeLabel: edge.label || (edge.isDefault ? '默认分支' : '条件分支'),
        targetTitle: nodeMap.get(edge.target)?.title ?? edge.target,
        priority: edge.priority ?? 1,
        isDefault: Boolean(edge.isDefault),
        logic,
        conditions,
        rawExpr: edge.conditionExpr,
        evaluate: (inputs) => {
          if (edge.isDefault || rules.length === 0) return false;
          return logic === 'OR'
            ? rules.some((r) => evalConditionRule(r, inputs))
            : rules.every((r) => evalConditionRule(r, inputs));
        },
      });
    }
  }

  const columns: DecisionRuleColumn[] = Array.from(fieldKeys).map((k) => ({
    key: k,
    label: fieldLabelMap[k] || k,
  }));

  return { columns, rows };
}
