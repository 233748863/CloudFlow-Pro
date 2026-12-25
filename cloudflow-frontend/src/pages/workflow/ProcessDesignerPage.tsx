import * as React from 'react';
import { useNavigate, useSearchParams } from 'react-router-dom';
import { useMutation, useQuery } from '@tanstack/react-query';
import {
  IconAdjustmentsHorizontal,
  IconArrowLeft,
  IconChevronDown,
  IconChevronUp,
  IconClock,
  IconDeviceFloppy,
  IconGitBranch,
  IconGitFork,
  IconMail,
  IconPlayerPlay,
  IconPlayerStop,
  IconRocket,
  IconSparkles,
  IconTrash,
  IconUserCheck,
  IconUsersGroup,
  IconX,
} from '@tabler/icons-react';
import {
  getDesignerView,
  previewSimulation,
  saveDesigner,
  type SimulationResultData,
} from '@/services/workflow/designer';
import { getRoles, getUsers } from '@/services/api/workflow/users';
import type { FieldPermissionItem } from '@/services/workflow/approvals';
import {
  FORM_FIELD_TYPE_LABELS,
  WORKFLOW_NODE_TYPE_LABELS,
  labelOf,
} from '@/lib/enum-labels';
import { PageHeader } from '@/components/patterns/page-header/PageHeader';
import { SegmentedControl } from '@/components/ui/segmented-control';
import { AgentCrew, type CrewHandoff, type CrewNode, type CrewNodeStatus } from '@/components/ui/agent-crew';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Textarea } from '@/components/ui/textarea';
import { Switch } from '@/components/ui/switch';
import { Badge } from '@/components/ui/badge';
import {
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
} from '@/components/ui/select';
import { toast } from '@/components/ui/toast';
import {
  createDefaultGraphModel,
  parseModelJsonToGraph,
  ProcessGraphCanvas,
  type DesignerGraphEdge,
  type DesignerGraphModel,
  type DesignerGraphNode,
  type WorkflowRunAnimationState,
} from './_components/ProcessGraphCanvas';
import { extractSchemaFields, flattenSchemaLeafFields } from './_components/FormSchemaRenderer';

type DesignerTab = 'CREW' | 'CANVAS' | 'PERMISSIONS';
type TimerDurationUnit = 'M' | 'H' | 'D';

const QUICK_ADD_NODE_TYPES: Array<{
  type: string;
  label: string;
  defaultTitle: string;
  icon: React.ReactNode;
}> = [
  { type: 'APPROVAL', label: '审批节点', defaultTitle: '主管审批', icon: <IconUserCheck className="size-3.5" stroke={1.8} /> },
  { type: 'COUNTERSIGN', label: '会签节点', defaultTitle: '多部门会签', icon: <IconUsersGroup className="size-3.5" stroke={1.8} /> },
  { type: 'EXCLUSIVE_GATEWAY', label: '条件网关', defaultTitle: '金额/条件分流', icon: <IconGitFork className="size-3.5" stroke={1.8} /> },
  { type: 'CC', label: '抄送节点', defaultTitle: '抄送知会', icon: <IconMail className="size-3.5" stroke={1.8} /> },
  { type: 'TIMER', label: '定时等待', defaultTitle: '定时提醒等待', icon: <IconClock className="size-3.5" stroke={1.8} /> },
  { type: 'END', label: '结束节点', defaultTitle: '流程结束', icon: <IconGitBranch className="size-3.5" stroke={1.8} /> },
];

function parseIsoDuration(raw?: unknown): { amount: number; unit: TimerDurationUnit } {
  const str = String(raw ?? 'PT1H').trim().toUpperCase();
  const dayMatch = /^P(\d+)D$/.exec(str);
  if (dayMatch) return { amount: Math.max(1, Number(dayMatch[1]) || 1), unit: 'D' };
  const hourMatch = /^PT(\d+)H$/.exec(str);
  if (hourMatch) return { amount: Math.max(1, Number(hourMatch[1]) || 1), unit: 'H' };
  const minMatch = /^PT(\d+)M$/.exec(str);
  if (minMatch) return { amount: Math.max(1, Number(minMatch[1]) || 30), unit: 'M' };
  return { amount: 1, unit: 'H' };
}

function buildIsoDuration(amount: number, unit: TimerDurationUnit): string {
  const safe = Math.max(1, Math.round(Number(amount) || 1));
  return unit === 'D' ? `P${safe}D` : `PT${safe}${unit}`;
}

function splitCsvValues(raw: unknown): string[] {
  return String(raw ?? '')
    .split(',')
    .map((s) => s.trim())
    .filter(Boolean);
}

export function ProcessDesignerPage() {
  const navigate = useNavigate();
  const [searchParams, setSearchParams] = useSearchParams();
  const definitionIdParam = searchParams.get('definitionId') || searchParams.get('id') || 'new';
  const formIdParam = searchParams.get('formId') || searchParams.get('formKey');

  const [tab, setTab] = React.useState<DesignerTab>('CREW');
  const [crewHandoffs, setCrewHandoffs] = React.useState<CrewHandoff[]>([]);
  const crewSeqRef = React.useRef(0);
  const [definitionId, setDefinitionId] = React.useState<string | undefined>(
    definitionIdParam !== 'new' ? definitionIdParam : undefined,
  );
  const [processName, setProcessName] = React.useState('新建审批流程');
  const [processKey, setProcessKey] = React.useState(() => `proc_${Date.now().toString(36)}`);
  const [description, setDescription] = React.useState('');
  const [categoryId, setCategoryId] = React.useState<number | undefined>(undefined);
  const [formId, setFormId] = React.useState<string>(formIdParam ?? '');
  const [versionLock, setVersionLock] = React.useState<number | undefined>(undefined);

  const [graph, setGraph] = React.useState<DesignerGraphModel>(() => createDefaultGraphModel());
  const [selectedNodeId, setSelectedNodeId] = React.useState<string | null>(null);
  const [selectedEdgeId, setSelectedEdgeId] = React.useState<string | null>(null);
  const [inspectorOpen, setInspectorOpen] = React.useState(true);
  const [permissions, setPermissions] = React.useState<FieldPermissionItem[]>([]);

  // 底部流光试跑控制台与动效播放器
  const [runDrawerOpen, setRunDrawerOpen] = React.useState(false);
  const [simVarsText, setSimVarsText] = React.useState('{\n  "amount": 5000,\n  "days": 3\n}');
  const [simResult, setSimResult] = React.useState<SimulationResultData | null>(null);
  const [runAnimation, setRunAnimation] = React.useState<WorkflowRunAnimationState | null>(null);
  const playTimersRef = React.useRef<number[]>([]);

  const clearPlayback = React.useCallback(() => {
    for (const id of playTimersRef.current) window.clearTimeout(id);
    playTimersRef.current = [];
  }, []);

  React.useEffect(() => clearPlayback, [clearPlayback]);

  const designerQuery = useQuery({
    queryKey: ['workflow', 'designer-view', definitionIdParam, formIdParam],
    queryFn: () => getDesignerView(definitionIdParam, formIdParam),
  });

  const usersQuery = useQuery({
    queryKey: ['workflow', 'designer-users'],
    queryFn: getUsers,
    staleTime: 5 * 60 * 1000,
  });

  const rolesQuery = useQuery({
    queryKey: ['workflow', 'designer-roles'],
    queryFn: getRoles,
    staleTime: 5 * 60 * 1000,
  });

  const view = designerQuery.data;

  React.useEffect(() => {
    if (!view) return;
    if (view.definition) {
      setDefinitionId(view.definition.definitionId);
      setProcessName(view.definition.processName || '未命名流程');
      setProcessKey(view.definition.processKey || `proc_${Date.now().toString(36)}`);
      setDescription(view.definition.description || '');
      setCategoryId(view.definition.categoryId);
      setFormId(view.definition.formId || formIdParam || '');
      setVersionLock(view.definition.versionLock);
      setGraph(parseModelJsonToGraph(view.definition.modelJson));
    } else {
      if (formIdParam) setFormId(formIdParam);
      if (view.boundForm?.formId) setFormId(view.boundForm.formId);
      if (view.categories?.[0]?.categoryId) setCategoryId(view.categories[0].categoryId);
    }
    setPermissions(view.fieldPermissions ?? []);
  }, [view, formIdParam]);

  const activeFormObj = React.useMemo(() => {
    if (!view) return null;
    if (formId) {
      const fromAvail = (view.availableForms ?? []).find((f) => f.formId === formId || f.formKey === formId);
      if (fromAvail) return fromAvail;
    }
    return view.boundForm ?? null;
  }, [view, formId]);

  const formLeafFields = React.useMemo(
    () => flattenSchemaLeafFields(extractSchemaFields(activeFormObj?.formSchema)),
    [activeFormObj?.formSchema],
  );

  const permissionNodes = React.useMemo(() => {
    const list: Array<{ nodeKey: string; label: string }> = [
      { nodeKey: '__START__', label: '发起申请节点' },
    ];
    for (const n of graph.nodes) {
      if (n.type === 'APPROVAL' || n.type === 'COUNTERSIGN' || n.type === 'CC') {
        list.push({ nodeKey: n.id, label: n.title || '未命名节点' });
      }
    }
    return list;
  }, [graph.nodes]);

  const [permNodeKey, setPermNodeKey] = React.useState('__START__');

  const getPerm = (nodeKey: string, fieldId: string): FieldPermissionItem => {
    const hit = permissions.find((p) => p.nodeKey === nodeKey && p.fieldId === fieldId);
    return (
      hit ?? {
        nodeKey,
        fieldId,
        visibleFlag: true,
        editableFlag: nodeKey === '__START__',
        requiredFlag: false,
      }
    );
  };

  const setPerm = (nodeKey: string, fieldId: string, patch: Partial<FieldPermissionItem>) => {
    setPermissions((prev) => {
      const idx = prev.findIndex((p) => p.nodeKey === nodeKey && p.fieldId === fieldId);
      const base = getPerm(nodeKey, fieldId);
      const updated = { ...base, ...patch };
      if (!updated.visibleFlag) {
        updated.editableFlag = false;
        updated.requiredFlag = false;
      }
      if (idx >= 0) {
        const copy = [...prev];
        copy[idx] = updated;
        return copy;
      }
      return [...prev, updated];
    });
  };

  const selectedNode = React.useMemo(
    () => graph.nodes.find((n) => n.id === selectedNodeId) ?? null,
    [graph.nodes, selectedNodeId],
  );
  const selectedEdge = React.useMemo(
    () => graph.edges.find((e) => e.id === selectedEdgeId) ?? null,
    [graph.edges, selectedEdgeId],
  );

  // 选中节点或连线时自动弹出右侧属性抽屉
  const handleSelectNode = React.useCallback((id: string | null) => {
    setSelectedNodeId(id);
    if (id) setInspectorOpen(true);
  }, []);

  const handleSelectEdge = React.useCallback((id: string | null) => {
    setSelectedEdgeId(id);
    if (id) setInspectorOpen(true);
  }, []);

  const updateSelectedNode = (patch: Partial<DesignerGraphNode>) => {
    if (!selectedNodeId) return;
    setGraph((prev) => ({
      ...prev,
      nodes: prev.nodes.map((n) => (n.id === selectedNodeId ? { ...n, ...patch } : n)),
    }));
  };

  const updateSelectedNodeProp = (key: string, val: unknown) => {
    if (!selectedNode) return;
    updateSelectedNode({ properties: { ...(selectedNode.properties ?? {}), [key]: val } });
  };

  const updateSelectedEdge = (patch: Partial<DesignerGraphEdge>) => {
    if (!selectedEdgeId) return;
    setGraph((prev) => ({
      ...prev,
      edges: prev.edges.map((e) => (e.id === selectedEdgeId ? { ...e, ...patch } : e)),
    }));
  };

  const serializeModelJson = () =>
    JSON.stringify({
      version: 2,
      nodes: graph.nodes.map((n) => ({
        id: n.id,
        type: n.type,
        title: n.title,
        label: n.title,
        x: n.x,
        y: n.y,
        properties: n.properties ?? {},
      })),
      edges: graph.edges.map((e) => ({
        id: e.id,
        source: e.source,
        target: e.target,
        label: e.label,
        condition: e.condition,
        isDefault: Boolean(e.isDefault),
      })),
    });

  const saveMutation = useMutation({
    mutationFn: (deployImmediately: boolean) => {
      if (!processName.trim() || !processKey.trim()) {
        throw new Error('请填写流程名称与流程编码');
      }
      const cat = (view?.categories ?? []).find((c) => c.categoryId === categoryId);
      return saveDesigner({
        definition: {
          definitionId,
          processName: processName.trim(),
          processKey: processKey.trim(),
          formId: formId || undefined,
          categoryId,
          category: cat?.categoryName,
          description: description.trim() || undefined,
          versionLock,
          modelJson: serializeModelJson(),
          changeLog: deployImmediately ? '设计器保存并发布' : '设计器保存草稿',
        },
        fieldPermissions: permissions,
        deployImmediately,
      });
    },
    onSuccess: (res) => {
      setDefinitionId(res.definitionId);
      toast({
        message: res.deployed
          ? `流程已保存并发布（v${res.version ?? 1}，权限 ${res.savedPermissionCount} 条）`
          : `草稿已保存（权限 ${res.savedPermissionCount} 条）`,
        state: 'success',
      });
      if (definitionIdParam === 'new' && res.definitionId) {
        setSearchParams({ definitionId: res.definitionId }, { replace: true });
      }
      void designerQuery.refetch();
    },
    onError: (err) => toast({ message: err instanceof Error ? err.message : '保存失败', state: 'error' }),
  });

  const playFlowSequence = React.useCallback(
    (nodeSequence: string[], hasErrors: boolean) => {
      clearPlayback();
      if (nodeSequence.length === 0) {
        setRunAnimation(null);
        return;
      }

      const durations: Record<string, number> = {};
      nodeSequence.forEach((nid, idx) => {
        durations[nid] = 14 + ((idx * 17 + nid.length * 7) % 45);
      });

      const schedule = (delay: number, fn: () => void) => {
        const tid = window.setTimeout(fn, delay);
        playTimersRef.current.push(tid);
      };

      const completed: string[] = [];
      let t = 0;

      nodeSequence.forEach((nodeId, idx) => {
        const prevNodeId = idx > 0 ? nodeSequence[idx - 1] : null;
        const hitEdge = prevNodeId
          ? graph.edges.find((e) => e.source === prevNodeId && e.target === nodeId)
          : undefined;

        if (hitEdge) {
          // 1. 沿连线发射流光脉冲（同步驱动自由画布与 AgentCrew 流光树）
          schedule(t, () => {
            if (prevNodeId) {
              const seq = ++crewSeqRef.current;
              setCrewHandoffs((prev) => [
                ...prev.slice(-12),
                { id: `sim-${seq}`, from: prevNodeId, to: nodeId, label: hitEdge.label || '流程流转' },
              ]);
            }
            setRunAnimation({
              running: true,
              activeNodeId: null,
              activeEdgeId: hitEdge.id,
              arrivedNodeId: null,
              completedNodeIds: [...completed],
              nodeDurations: durations,
            });
          });
          t += 560;
        }

        // 2. 流光抵达节点：入端口发光 + 节点顶部光斑 + 三层流光描边
        schedule(t, () => {
          setRunAnimation({
            running: true,
            activeNodeId: nodeId,
            activeEdgeId: null,
            arrivedNodeId: prevNodeId ? nodeId : null,
            completedNodeIds: [...completed],
            nodeDurations: durations,
          });
        });
        t += 680;

        // 3. 当前节点执行完成，切换绿色对勾与耗时徽章
        completed.push(nodeId);
        const snapshotCompleted = [...completed];
        const isLast = idx === nodeSequence.length - 1;
        schedule(t, () => {
          setRunAnimation({
            running: !isLast,
            activeNodeId: null,
            activeEdgeId: null,
            arrivedNodeId: null,
            completedNodeIds: snapshotCompleted,
            failedNodeIds: isLast && hasErrors ? [nodeId] : [],
            nodeDurations: durations,
          });
        });
        t += 140;
      });
    },
    [clearPlayback, graph.edges],
  );

  const simMutation = useMutation({
    mutationFn: () => {
      let variables: Record<string, unknown> = {};
      try {
        variables = JSON.parse(simVarsText || '{}') as Record<string, unknown>;
      } catch {
        throw new Error('测试表单数据必须为合法的键值对格式');
      }
      return previewSimulation({
        modelJson: serializeModelJson(),
        variables,
        simulateAllBranches: false,
        maxDepth: 50,
      });
    },
    onSuccess: (res) => {
      setSimResult(res);
      setRunDrawerOpen(true);
      const firstPath = res.paths?.[0]?.nodeIds ?? [];
      if (firstPath.length > 0) {
        playFlowSequence(firstPath, !res.success);
      } else {
        // 若后端未返回具体路径，按本地图从开始节点做可视遍历预览
        const start = graph.nodes.find((n) => n.type === 'START') ?? graph.nodes[0];
        if (start) {
          const seq: string[] = [];
          const seen = new Set<string>();
          let curr: string | undefined = start.id;
          while (curr && !seen.has(curr) && seq.length < 24) {
            seen.add(curr);
            seq.push(curr);
            curr = graph.edges.find((e) => e.source === curr)?.target;
          }
          playFlowSequence(seq, !res.success);
        }
      }
      toast({
        message: res.success
          ? `流程试跑完成，命中 ${res.paths?.length ?? 0} 条执行路径`
          : '流程试跑发现配置告警，请查看底部诊断详情',
        state: res.success ? 'success' : 'warning',
      });
    },
    onError: (err) => toast({ message: err instanceof Error ? err.message : '流程试跑失败', state: 'error' }),
  });

  const handleStopSimulation = React.useCallback(() => {
    clearPlayback();
    setRunAnimation(null);
  }, [clearPlayback]);

  const simulatedNodeIds = React.useMemo(() => {
    const set = new Set<string>();
    for (const p of simResult?.paths ?? []) {
      for (const id of p.nodeIds ?? []) set.add(id);
    }
    return Array.from(set);
  }, [simResult]);

  // 快捷向当前选中节点（或流程末尾）追加下游节点，并同步发射流光脉冲
  const appendDesignerNode = React.useCallback(
    (type: string, defaultTitle: string, explicitParentId?: string) => {
      const newId = `${type.toLowerCase()}_${Date.now().toString(36)}_${Math.random().toString(36).slice(2, 5)}`;
      let attachedFromId: string | null = null;
      setGraph((prev) => {
        const startNode = prev.nodes.find((n) => n.type === 'START') ?? prev.nodes[0];
        const explicit = explicitParentId ? prev.nodes.find((n) => n.id === explicitParentId) : undefined;
        const selected = selectedNodeId ? prev.nodes.find((n) => n.id === selectedNodeId) : undefined;
        const fallbackParent =
          explicit ??
          (selected && selected.type !== 'END' ? selected : undefined) ??
          [...prev.nodes].reverse().find((n) => n.type !== 'END') ??
          startNode;

        const baseX = (fallbackParent?.x ?? 120) + 240;
        const siblingsCount = fallbackParent
          ? prev.edges.filter((e) => e.source === fallbackParent.id).length
          : 0;
        const baseY = (fallbackParent?.y ?? 160) + siblingsCount * 116;

        const newNode: DesignerGraphNode = {
          id: newId,
          type,
          title: defaultTitle,
          x: baseX,
          y: baseY,
          properties:
            type === 'APPROVAL'
              ? { assigneeType: 'DEPT_LEADER', timeoutHours: 24 }
              : type === 'TIMER'
                ? { duration: 'PT1H' }
                : {},
        };

        const nextEdges = [...prev.edges];
        if (fallbackParent) {
          attachedFromId = fallbackParent.id;
          nextEdges.push({
            id: `edge_${Date.now().toString(36)}_${Math.random().toString(36).slice(2, 5)}`,
            source: fallbackParent.id,
            target: newId,
          });
        }
        return {
          nodes: [...prev.nodes, newNode],
          edges: nextEdges,
        };
      });

      setSelectedNodeId(newId);
      setSelectedEdgeId(null);
      setInspectorOpen(true);
      if (attachedFromId) {
        const fromId = attachedFromId;
        window.setTimeout(() => {
          const seq = ++crewSeqRef.current;
          setCrewHandoffs((prev) => [
            ...prev.slice(-10),
            { id: `add-${seq}`, from: fromId, to: newId, label: `新增${defaultTitle}` },
          ]);
        }, 120);
      }
      toast({ message: `已新增「${defaultTitle}」，可在右侧属性面板配置规则`, state: 'success' });
    },
    [selectedNodeId],
  );

  const removeDesignerNode = React.useCallback(
    (nodeId: string) => {
      const target = graph.nodes.find((n) => n.id === nodeId);
      if (!target || target.type === 'START') {
        toast({ message: '开始节点不可删除', state: 'warning' });
        return;
      }
      setGraph((prev) => {
        const inEdges = prev.edges.filter((e) => e.target === nodeId);
        const outEdges = prev.edges.filter((e) => e.source === nodeId);
        const keptEdges = prev.edges.filter((e) => e.source !== nodeId && e.target !== nodeId);
        // 若是线性串联单入单出，自动重连上下游
        if (inEdges.length === 1 && outEdges.length === 1 && inEdges[0].source !== outEdges[0].target) {
          keptEdges.push({
            id: `edge_relink_${Date.now().toString(36)}`,
            source: inEdges[0].source,
            target: outEdges[0].target,
          });
        }
        return {
          nodes: prev.nodes.filter((n) => n.id !== nodeId),
          edges: keptEdges,
        };
      });
      if (selectedNodeId === nodeId) setSelectedNodeId(null);
      toast({ message: `已移除节点「${target.title}」`, state: 'success' });
    },
    [graph.nodes, selectedNodeId],
  );

  // 将当前流程 graph 实时构造成 1:1 affectui AgentCrew 层级节点树
  const designerCrewRoot = React.useMemo<CrewNode>(() => {
    const startNode = graph.nodes.find((n) => n.type === 'START') ?? graph.nodes[0];
    if (!startNode) {
      return {
        id: 'empty-start',
        name: processName || '新建审批流程',
        subtitle: '暂无节点',
        status: 'idle',
        activity: '点击上方按钮添加审批与流转节点',
      };
    }

    const nodeMap = new Map(graph.nodes.map((n) => [n.id, n]));
    const outMap = new Map<string, DesignerGraphEdge[]>();
    for (const edge of graph.edges) {
      const list = outMap.get(edge.source) ?? [];
      list.push(edge);
      outMap.set(edge.source, list);
    }

    const visited = new Set<string>();
    const resolveNodeStatus = (n: DesignerGraphNode): CrewNodeStatus => {
      if (runAnimation?.failedNodeIds?.includes(n.id)) return 'failed';
      if (runAnimation?.activeNodeId === n.id) return 'active';
      if (runAnimation?.completedNodeIds?.includes(n.id)) return 'done';
      if (selectedNodeId === n.id) return 'active';
      if (n.type === 'START' || n.type === 'EXCLUSIVE_GATEWAY' || n.type === 'PARALLEL_GATEWAY' || n.type === 'INCLUSIVE_GATEWAY') {
        return 'active';
      }
      if (n.type === 'APPROVAL' || n.type === 'COUNTERSIGN') return 'waiting';
      if (n.type === 'END') return 'done';
      return 'idle';
    };

    const describeNodeActivity = (n: DesignerGraphNode): string => {
      if (runAnimation?.activeNodeId === n.id) return '正在流光试跑执行当前节点…';
      if (runAnimation?.completedNodeIds?.includes(n.id)) {
        const ms = runAnimation.nodeDurations?.[n.id];
        return ms ? `试跑通过 · 预计耗时 ${ms}ms` : '试跑验证已通过';
      }
      const props = n.properties ?? {};
      if (n.type === 'START') return `${processName || '审批流程'} · 发起申请入口`;
      if (n.type === 'APPROVAL' || n.type === 'COUNTERSIGN') {
        const who = String(props.assigneeType || 'DEPT_LEADER');
        const map: Record<string, string> = {
          DEPT_LEADER: '直属部门负责人审批',
          ROLE: '按指定角色指派审批',
          USER: '指定具体人员审批',
          INITIATOR_SELF: '申请人本人确认',
        };
        const timeout = props.timeoutHours ? ` · 超时 ${props.timeoutHours}h` : '';
        return `${map[who] || '人工审批节点'}${timeout}`;
      }
      if (n.type === 'EXCLUSIVE_GATEWAY' || n.type === 'PARALLEL_GATEWAY' || n.type === 'INCLUSIVE_GATEWAY') {
        const branches = (outMap.get(n.id) ?? []).length;
        return `按条件路由分发 · ${branches} 条分支`;
      }
      if (n.type === 'TIMER') return `定时等待 · ${String(props.duration || 'PT1H')}`;
      if (n.type === 'CC') return '审批通过后自动抄送通知';
      if (n.type === 'END') return '流程归档并触发业务回调';
      return labelOf(n.type, WORKFLOW_NODE_TYPE_LABELS);
    };

    const buildTree = (node: DesignerGraphNode, incomingEdge?: DesignerGraphEdge, depth = 0): CrewNode => {
      visited.add(node.id);
      const edges = outMap.get(node.id) ?? [];
      const childNodes: CrewNode[] = [];
      if (depth < 8) {
        for (const e of edges) {
          const target = nodeMap.get(e.target);
          if (target && !visited.has(target.id)) {
            childNodes.push(buildTree(target, e, depth + 1));
          }
        }
      }
      const typeLabel = labelOf(node.type, WORKFLOW_NODE_TYPE_LABELS);
      const isSelected = selectedNodeId === node.id;
      const dur = runAnimation?.nodeDurations?.[node.id];
      const inEdges = graph.edges.filter((e) => e.target === node.id);
      const outEdges = graph.edges.filter((e) => e.source === node.id);
      const prevTitle = incomingEdge ? nodeMap.get(incomingEdge.source)?.title : undefined;
      const nextTitles = outEdges
        .map((e) => nodeMap.get(e.target)?.title)
        .filter((t): t is string => Boolean(t));
      const routeParts: string[] = [];
      if (prevTitle) routeParts.push(`上游：${prevTitle}`);
      if (nextTitles.length > 0) routeParts.push(`下游：${nextTitles.join('、')}`);
      if (incomingEdge?.condition) routeParts.push(`条件：${incomingEdge.condition}`);

      const customActions =
        node.type === 'START'
          ? [{ action: 'approve' as const, label: '追加下游', primary: true }]
          : node.type === 'END'
            ? [
                { action: 'inspect' as const, label: '编辑属性', primary: true },
                { action: 'decline' as const, label: '删除' },
              ]
            : [
                { action: 'approve' as const, label: '追加下游', primary: true },
                { action: 'decline' as const, label: '删除' },
              ];

      return {
        id: node.id,
        name: node.title || typeLabel,
        subtitle: isSelected ? `${typeLabel} · 已选中` : typeLabel,
        status: resolveNodeStatus(node),
        activity: describeNodeActivity(node),
        progress: runAnimation?.completedNodeIds?.includes(node.id)
          ? 1
          : runAnimation?.activeNodeId === node.id
            ? 0.72
            : node.type === 'END'
              ? 1
              : node.type === 'START'
                ? 0.25
                : 0.55,
        progressTitle: dur ? '试跑耗时' : '节点类型',
        progressLabel: dur ? `${dur}ms` : typeLabel,
        metricLabel: '连线关系',
        metricValue: `${inEdges.length} 入 · ${outEdges.length} 出`,
        task: routeParts.length > 0 ? routeParts.join(' · ') : describeNodeActivity(node),
        last: incomingEdge?.label
          ? { from: '分支条件', text: incomingEdge.label }
          : incomingEdge?.condition
            ? { from: '路由规则', text: incomingEdge.condition }
            : undefined,
        messageLabel: '改名',
        messagePlaceholder: `输入「${node.title || typeLabel}」的新名称…`,
        customActions,
        children: childNodes.length > 0 ? childNodes : undefined,
        payload: node,
      };
    };

    const rootTree = buildTree(startNode, undefined, 0);
    const detached = graph.nodes.filter((n) => !visited.has(n.id));
    if (detached.length > 0) {
      rootTree.children = [
        ...(rootTree.children ?? []),
        {
          id: '__detached_bucket__',
          name: '未连线游离节点',
          subtitle: `${detached.length} 个待接续`,
          status: 'paused',
          activity: '可在自由画布拖线连接，或点此查看',
          hideMessageAction: true,
          customActions: [{ action: 'inspect', label: '前往自由画布', primary: true }],
          children: detached.map((dn) => ({
            id: dn.id,
            name: dn.title || labelOf(dn.type, WORKFLOW_NODE_TYPE_LABELS),
            subtitle: labelOf(dn.type, WORKFLOW_NODE_TYPE_LABELS),
            status: 'idle' as const,
            activity: '尚未连接到主流程路径',
            messageLabel: '改名',
            messagePlaceholder: `输入「${dn.title || '节点'}」的新名称…`,
            customActions: [
              { action: 'inspect', label: '编辑属性', primary: true },
              { action: 'decline', label: '删除' },
            ],
            payload: dn,
          })),
        },
      ];
    }
    return rootTree;
  }, [graph, processName, runAnimation, selectedNodeId]);

  return (
    <div className="flex h-full min-h-0 flex-col">
      <PageHeader
        title="一体化流程设计器"
        extraLeft={
          <div className="flex items-center gap-2">
            <SegmentedControl
              size="sm"
              value={tab}
              onChange={(next) => setTab(next as DesignerTab)}
              options={[
                { value: 'CREW', label: '流光树编排', count: graph.nodes.length },
                { value: 'CANVAS', label: '自由画布' },
                { value: 'PERMISSIONS', label: '字段权限矩阵', count: permissions.length },
              ]}
            />
            <span className="hidden max-w-[200px] truncate rounded-[8px] border border-border bg-[#FAFAFA] px-2.5 py-1 text-xs font-medium text-foreground dark:bg-[#1E1E22] xl:inline-block">
              {processName}
            </span>
          </div>
        }
        actions={
          <>
            <Button variant="ghost" size="default" onClick={() => navigate('/workflow/definitions')}>
              <IconArrowLeft className="size-3.5" stroke={1.75} />
              <span>返回列表</span>
            </Button>
            {tab !== 'PERMISSIONS' ? (
              <>
                <Button
                  variant="outline"
                  size="default"
                  disabled={simMutation.isPending}
                  onClick={() => {
                    if (runAnimation?.running) handleStopSimulation();
                    else simMutation.mutate();
                  }}
                >
                  {runAnimation?.running ? (
                    <IconPlayerStop className="size-3.5" stroke={1.8} />
                  ) : (
                    <IconPlayerPlay className="size-3.5" stroke={1.8} />
                  )}
                  <span>{runAnimation?.running ? '停止流光试跑' : '流光试跑'}</span>
                </Button>
                <Button
                  variant="outline"
                  size="default"
                  onClick={() => setRunDrawerOpen((v) => !v)}
                >
                  <IconSparkles className="size-3.5" stroke={1.8} />
                  <span>试跑控制台</span>
                </Button>
              </>
            ) : null}
            <Button
              variant="outline"
              size="default"
              disabled={saveMutation.isPending}
              onClick={() => saveMutation.mutate(false)}
            >
              <IconDeviceFloppy className="size-3.5" stroke={1.75} />
              <span>保存草稿</span>
            </Button>
            <Button
              size="default"
              disabled={saveMutation.isPending}
              onClick={() => saveMutation.mutate(true)}
            >
              <IconRocket className="size-3.5" stroke={1.75} />
              <span>保存并发布</span>
            </Button>
          </>
        }
      />

      <div className="flex min-h-0 flex-1 flex-col overflow-hidden p-3">
        {tab === 'CREW' || tab === 'CANVAS' ? (
          <div className="flex min-h-0 flex-1 flex-col gap-2.5">
            {/* 沉浸式双模式舞台（AgentCrew 流光树编排 / 自由拖拽画布）+ 右侧浮动属性检查器 */}
            <div className="relative min-h-0 flex-1">
              {tab === 'CREW' ? (
                <div
                  className="flex h-full min-h-0 flex-col gap-3 overflow-y-auto rounded-[18px] bg-[#F0F0F0] p-2 dark:bg-[#161618]"
                  style={{ paddingRight: inspectorOpen ? 344 : 8 }}
                >
                  {/* 顶部快捷新增节点工具条 */}
                  <div className="flex flex-wrap items-center justify-between gap-2 rounded-[13px] border border-[#E5E5E5] bg-card px-3.5 py-2 shadow-[0_1px_2px_rgba(0,0,0,0.03)] dark:border-[#2A2A2E]">
                    <div className="flex flex-wrap items-center gap-1.5">
                      <span className="mr-1 text-xs font-medium text-muted-foreground">
                        {selectedNode ? `在「${selectedNode.title}」后追加：` : '快捷新增节点：'}
                      </span>
                      {QUICK_ADD_NODE_TYPES.map((item) => (
                        <Button
                          key={item.type}
                          type="button"
                          size="xs"
                          variant="outline"
                          onClick={() => appendDesignerNode(item.type, item.defaultTitle)}
                        >
                          {item.icon}
                          <span>{item.label}</span>
                        </Button>
                      ))}
                    </div>
                    {selectedNode && selectedNode.type !== 'START' ? (
                      <Button
                        type="button"
                        size="xs"
                        variant="destructive"
                        onClick={() => removeDesignerNode(selectedNode.id)}
                      >
                        <IconTrash className="size-3" />
                        <span>删除所选节点</span>
                      </Button>
                    ) : null}
                  </div>

                  {/* 1:1 affectui AgentCrew 实时流光流程树画布 */}
                  <div className="min-h-0 flex-1 overflow-auto rounded-[14px] border border-[#E5E5E5] bg-card px-6 py-6 shadow-[0_1px_2px_rgba(0,0,0,0.04)] dark:border-[#2A2A2E]">
                    <AgentCrew
                      title={`${processName} · 流程流光编排树（点击节点编辑属性，点击顶部「流光试跑」实时预览流转）`}
                      unitLabel="流程节点"
                      root={designerCrewRoot}
                      handoffs={crewHandoffs}
                      autoPulse={!runAnimation?.running}
                      onSelect={(crewNode) => {
                        const raw = crewNode.payload as DesignerGraphNode | undefined;
                        if (raw) {
                          setSelectedNodeId(raw.id);
                          setSelectedEdgeId(null);
                          setInspectorOpen(true);
                        }
                      }}
                      onSteer={(crewNode, action, msg) => {
                        if (crewNode.id === '__detached_bucket__') {
                          setTab('CANVAS');
                          return;
                        }
                        const raw = crewNode.payload as DesignerGraphNode | undefined;
                        if (!raw) return;
                        if (action === 'message' && msg) {
                          setGraph((prev) => ({
                            ...prev,
                            nodes: prev.nodes.map((n) =>
                              n.id === raw.id ? { ...n, title: msg } : n,
                            ),
                          }));
                          toast({ message: `节点已重命名为「${msg}」`, state: 'success' });
                          return;
                        }
                        if (action === 'approve' || action === 'inspect') {
                          setSelectedNodeId(raw.id);
                          setSelectedEdgeId(null);
                          setInspectorOpen(true);
                          if (action === 'approve' && raw.type !== 'END') {
                            appendDesignerNode('APPROVAL', '下一级审批', raw.id);
                          }
                          return;
                        }
                        if (action === 'decline' || action === 'stop') {
                          removeDesignerNode(raw.id);
                        }
                      }}
                    />
                  </div>
                </div>
              ) : (
                <ProcessGraphCanvas
                  model={graph}
                  onChange={setGraph}
                  selectedNodeId={selectedNodeId}
                  selectedEdgeId={selectedEdgeId}
                  onSelectNode={handleSelectNode}
                  onSelectEdge={handleSelectEdge}
                  highlightedNodeIds={simulatedNodeIds}
                  runAnimation={runAnimation}
                  onRunSimulation={() => simMutation.mutate()}
                  onStopSimulation={handleStopSimulation}
                  rightPanelWidth={inspectorOpen ? 336 : 0}
                  className="h-full"
                />
              )}

              {/* 右上角折叠态唤醒按钮 */}
              {!inspectorOpen ? (
                <button
                  type="button"
                  onClick={() => setInspectorOpen(true)}
                  className="cf-wf-float absolute right-3 top-3 z-20 inline-flex h-8 cursor-pointer items-center gap-1.5 rounded-[8px] border border-border/80 bg-card/95 px-2.5 text-xs font-medium text-foreground backdrop-blur-sm hover:bg-slate-50"
                >
                  <IconAdjustmentsHorizontal className="size-3.5 text-primary" stroke={1.8} />
                  <span>属性面板</span>
                </button>
              ) : (
                /* 右侧浮动属性检查器（ui-vault Floating Inspector） */
                <aside
                  data-slot="wf-inspector"
                  className="cf-wf-float cf-wf-pop absolute bottom-3 right-3 top-3 z-20 flex w-[324px] flex-col overflow-hidden rounded-[10px] border border-border/80 bg-card/96 text-xs backdrop-blur-sm"
                >
                  <div className="flex h-11 shrink-0 items-center justify-between border-b border-border/70 px-3.5">
                    <div className="flex min-w-0 items-center gap-2">
                      <span className="truncate text-[13px] font-semibold text-foreground">
                        {selectedNode ? '节点属性' : selectedEdge ? '连线条件' : '流程全局属性'}
                      </span>
                      {selectedNode ? (
                        <Badge tone="info">{labelOf(selectedNode.type, WORKFLOW_NODE_TYPE_LABELS)}</Badge>
                      ) : null}
                    </div>
                    <div className="flex items-center gap-1">
                      {selectedNode || selectedEdge ? (
                        <button
                          type="button"
                          onClick={() => {
                            setSelectedNodeId(null);
                            setSelectedEdgeId(null);
                          }}
                          className="cursor-pointer rounded-[5px] px-1.5 py-0.5 text-[11px] text-muted-foreground hover:bg-slate-100 hover:text-foreground"
                        >
                          全局设置
                        </button>
                      ) : null}
                      <button
                        type="button"
                        onClick={() => setInspectorOpen(false)}
                        title="收起属性面板"
                        className="grid size-6 cursor-pointer place-items-center rounded-[5px] text-muted-foreground hover:bg-slate-100 hover:text-foreground"
                      >
                        <IconX className="size-3.5" stroke={1.8} />
                      </button>
                    </div>
                  </div>

                  <div className="flex-1 space-y-3 overflow-y-auto p-3.5">
                    {selectedNode ? (
                      <>
                        <div className="space-y-1">
                          <label className="font-medium text-muted-foreground">节点名称</label>
                          <Input
                            value={selectedNode.title}
                            onChange={(e) => updateSelectedNode({ title: e.target.value })}
                          />
                        </div>
                        <div className="space-y-1">
                          <label className="font-medium text-muted-foreground">节点编号</label>
                          <Input value={selectedNode.id} disabled />
                        </div>

                        {(selectedNode.type === 'APPROVAL' || selectedNode.type === 'COUNTERSIGN') ? (
                          <>
                            <div className="space-y-1">
                              <label className="font-medium text-muted-foreground">审批人选人策略</label>
                              <Select
                                value={String(selectedNode.properties?.approverType ?? 'DEPT_LEADER')}
                                onValueChange={(v) => {
                                  if (!v) return;
                                  const nextProps: Record<string, unknown> = {
                                    ...(selectedNode.properties ?? {}),
                                    approverType: v,
                                  };
                                  if (v === 'DEPT_LEADER' || v === 'INITIATOR_SELECT') {
                                    nextProps.approverValue = '';
                                  }
                                  updateSelectedNode({ properties: nextProps });
                                }}
                              >
                                <SelectTrigger className="w-full">
                                  <SelectValue placeholder="选择审批人策略" />
                                </SelectTrigger>
                                <SelectContent>
                                  <SelectItem value="DEPT_LEADER">直属部门主管</SelectItem>
                                  <SelectItem value="USER">指定成员</SelectItem>
                                  <SelectItem value="ROLE">指定角色</SelectItem>
                                  <SelectItem value="INITIATOR_SELECT">发起人自选</SelectItem>
                                </SelectContent>
                              </Select>
                            </div>

                            {(() => {
                              const approverType = String(selectedNode.properties?.approverType ?? 'DEPT_LEADER');
                              const selectedValues = splitCsvValues(selectedNode.properties?.approverValue);
                              const toggleValue = (val: string) => {
                                const exists = selectedValues.includes(val);
                                const next = exists
                                  ? selectedValues.filter((item) => item !== val)
                                  : [...selectedValues, val];
                                updateSelectedNodeProp('approverValue', next.join(','));
                              };

                              if (approverType === 'DEPT_LEADER') {
                                return (
                                  <div className="rounded-[6px] border border-border/80 bg-slate-50/80 px-2.5 py-2 text-muted-foreground">
                                    提交申请后，系统自动按发起人所在部门匹配直属主管审批。
                                  </div>
                                );
                              }
                              if (approverType === 'INITIATOR_SELECT') {
                                return (
                                  <div className="rounded-[6px] border border-border/80 bg-slate-50/80 px-2.5 py-2 text-muted-foreground">
                                    由发起人在提交申请单时自行选择本次审批人。
                                  </div>
                                );
                              }
                              if (approverType === 'USER') {
                                const userList = usersQuery.data ?? [];
                                return (
                                  <div className="space-y-1.5">
                                    <label className="font-medium text-muted-foreground">指定审批成员（可多选）</label>
                                    {selectedValues.length > 0 ? (
                                      <div className="flex flex-wrap gap-1.5 rounded-[6px] border border-border bg-slate-50/60 p-2">
                                        {selectedValues.map((uid) => {
                                          const hit = userList.find((u) => u.id === uid);
                                          const label = hit
                                            ? `${hit.name}${hit.deptName ? ` · ${hit.deptName}` : ''}`
                                            : `成员 #${uid}`;
                                          return (
                                            <button
                                              key={uid}
                                              type="button"
                                              onClick={() => toggleValue(uid)}
                                              className="inline-flex cursor-pointer items-center gap-1 rounded-[5px] bg-primary/10 px-2 py-0.5 text-xs font-medium text-primary hover:bg-primary/20"
                                            >
                                              <span>{label}</span>
                                              <span aria-hidden>×</span>
                                            </button>
                                          );
                                        })}
                                      </div>
                                    ) : null}
                                    <Select
                                      value=""
                                      onValueChange={(uid) => {
                                        if (uid && !selectedValues.includes(uid)) {
                                          updateSelectedNodeProp('approverValue', [...selectedValues, uid].join(','));
                                        }
                                      }}
                                    >
                                      <SelectTrigger className="w-full">
                                        <SelectValue placeholder={userList.length ? '点击添加审批成员…' : '正在加载企业成员…'} />
                                      </SelectTrigger>
                                      <SelectContent>
                                        {userList.map((u) => (
                                          <SelectItem key={u.id} value={u.id}>
                                            {u.name}{u.deptName ? `（${u.deptName}）` : ''}
                                          </SelectItem>
                                        ))}
                                      </SelectContent>
                                    </Select>
                                  </div>
                                );
                              }
                              const roleList = rolesQuery.data ?? [];
                              return (
                                <div className="space-y-1.5">
                                  <label className="font-medium text-muted-foreground">指定审批角色（可多选）</label>
                                  {roleList.length > 0 ? (
                                    <div className="flex max-h-36 flex-wrap gap-1.5 overflow-y-auto rounded-[6px] border border-border p-2">
                                      {roleList.map((r) => {
                                        const key = r.roleKey || r.code || r.id;
                                        const active = selectedValues.includes(key);
                                        return (
                                          <button
                                            key={key}
                                            type="button"
                                            onClick={() => toggleValue(key)}
                                            className={
                                              active
                                                ? 'cursor-pointer rounded-[5px] border border-primary bg-primary/10 px-2 py-1 text-xs font-medium text-primary'
                                                : 'cursor-pointer rounded-[5px] border border-border bg-card px-2 py-1 text-xs text-foreground hover:bg-slate-50'
                                            }
                                          >
                                            {r.name}
                                          </button>
                                        );
                                      })}
                                    </div>
                                  ) : (
                                    <div className="rounded-[6px] border border-border px-2.5 py-2 text-muted-foreground">
                                      暂无可选角色，请先在系统管理中配置角色
                                    </div>
                                  )}
                                </div>
                              );
                            })()}

                            <div className="space-y-1">
                              <label className="font-medium text-muted-foreground">签批模式</label>
                              <Select
                                value={String(selectedNode.properties?.signMode ?? 'SINGLE')}
                                onValueChange={(v) => {
                                  if (v) updateSelectedNodeProp('signMode', v);
                                }}
                              >
                                <SelectTrigger className="w-full">
                                  <SelectValue placeholder="选择签批模式" />
                                </SelectTrigger>
                                <SelectContent>
                                  <SelectItem value="SINGLE">单人审批</SelectItem>
                                  <SelectItem value="OR">或签（任一人通过）</SelectItem>
                                  <SelectItem value="ALL">会签（全员通过）</SelectItem>
                                  <SelectItem value="PERCENT">按通过比例会签</SelectItem>
                                  <SelectItem value="SEQUENTIAL">依次审批</SelectItem>
                                </SelectContent>
                              </Select>
                            </div>
                            <div className="space-y-1">
                              <label className="font-medium text-muted-foreground">审批人为空策略</label>
                              <Select
                                value={String(selectedNode.properties?.emptyAssigneePolicy ?? 'BLOCK')}
                                onValueChange={(v) => {
                                  if (v) updateSelectedNodeProp('emptyAssigneePolicy', v);
                                }}
                              >
                                <SelectTrigger className="w-full">
                                  <SelectValue placeholder="选择空审批人处理方式" />
                                </SelectTrigger>
                                <SelectContent>
                                  <SelectItem value="BLOCK">阻断并提示异常（推荐）</SelectItem>
                                  <SelectItem value="AUTO_PASS">自动跳过当前节点</SelectItem>
                                  <SelectItem value="ADMIN">转交流程管理员</SelectItem>
                                </SelectContent>
                              </Select>
                            </div>
                          </>
                        ) : null}

                        {selectedNode.type === 'TIMER' ? (
                          (() => {
                            const parsed = parseIsoDuration(selectedNode.properties?.duration);
                            const presets: Array<{ label: string; iso: string }> = [
                              { label: '30分钟', iso: 'PT30M' },
                              { label: '1小时', iso: 'PT1H' },
                              { label: '4小时', iso: 'PT4H' },
                              { label: '1天', iso: 'P1D' },
                              { label: '3天', iso: 'P3D' },
                            ];
                            const currentIso = buildIsoDuration(parsed.amount, parsed.unit);
                            return (
                              <div className="space-y-2">
                                <label className="font-medium text-muted-foreground">等待时长</label>
                                <div className="grid grid-cols-5 gap-2">
                                  <Input
                                    type="number"
                                    min={1}
                                    className="col-span-3"
                                    value={parsed.amount}
                                    onChange={(e) => {
                                      const nextAmt = Math.max(1, Number(e.target.value) || 1);
                                      updateSelectedNodeProp('duration', buildIsoDuration(nextAmt, parsed.unit));
                                    }}
                                  />
                                  <div className="col-span-2">
                                    <Select
                                      value={parsed.unit}
                                      onValueChange={(u) => {
                                        if (u === 'M' || u === 'H' || u === 'D') {
                                          updateSelectedNodeProp('duration', buildIsoDuration(parsed.amount, u));
                                        }
                                      }}
                                    >
                                      <SelectTrigger className="w-full">
                                        <SelectValue />
                                      </SelectTrigger>
                                      <SelectContent>
                                        <SelectItem value="M">分钟</SelectItem>
                                        <SelectItem value="H">小时</SelectItem>
                                        <SelectItem value="D">天</SelectItem>
                                      </SelectContent>
                                    </Select>
                                  </div>
                                </div>
                                <div className="flex flex-wrap gap-1.5">
                                  {presets.map((preset) => (
                                    <button
                                      key={preset.iso}
                                      type="button"
                                      onClick={() => updateSelectedNodeProp('duration', preset.iso)}
                                      className={
                                        currentIso === preset.iso
                                          ? 'cursor-pointer rounded-[5px] border border-primary bg-primary/10 px-2 py-0.5 text-[11px] font-medium text-primary'
                                          : 'cursor-pointer rounded-[5px] border border-border bg-slate-50 px-2 py-0.5 text-[11px] text-muted-foreground hover:text-foreground'
                                      }
                                    >
                                      {preset.label}
                                    </button>
                                  ))}
                                </div>
                              </div>
                            );
                          })()
                        ) : null}

                        {/* 上下游连线自由管理（查看、断开、下拉直接建连/改连） */}
                        {(() => {
                          const incoming = graph.edges.filter((e) => e.target === selectedNode.id);
                          const outgoing = graph.edges.filter((e) => e.source === selectedNode.id);
                          const titleOf = (nid: string) =>
                            graph.nodes.find((n) => n.id === nid)?.title || nid;
                          const connectableTargets = graph.nodes.filter(
                            (n) =>
                              n.id !== selectedNode.id &&
                              n.type !== 'START' &&
                              !outgoing.some((e) => e.target === n.id),
                          );
                          return (
                            <div className="space-y-2.5 border-t border-border pt-3">
                              <div className="font-medium text-muted-foreground">节点连线管理</div>
                              <div className="space-y-1.5">
                                <div className="text-[11px] text-muted-foreground">上游来源（{incoming.length}）</div>
                                {incoming.length === 0 ? (
                                  <div className="text-[11px] text-slate-400">暂无上游连线</div>
                                ) : (
                                  incoming.map((edge) => (
                                    <div
                                      key={edge.id}
                                      className="flex items-center justify-between rounded-[6px] border border-border bg-slate-50/70 px-2.5 py-1.5"
                                    >
                                      <button
                                        type="button"
                                        onClick={() => {
                                          setSelectedEdgeId(edge.id);
                                          setSelectedNodeId(null);
                                        }}
                                        className="cursor-pointer truncate text-left text-foreground hover:text-primary"
                                      >
                                        {titleOf(edge.source)} → {selectedNode.title}
                                      </button>
                                      <button
                                        type="button"
                                        onClick={() =>
                                          setGraph((prev) => ({
                                            ...prev,
                                            edges: prev.edges.filter((e) => e.id !== edge.id),
                                          }))
                                        }
                                        className="ml-2 shrink-0 cursor-pointer text-slate-400 hover:text-rose-500"
                                        title="断开连线"
                                      >
                                        ×
                                      </button>
                                    </div>
                                  ))
                                )}
                              </div>

                              <div className="space-y-1.5">
                                <div className="text-[11px] text-muted-foreground">下游去向（{outgoing.length}）</div>
                                {outgoing.length === 0 ? (
                                  <div className="text-[11px] text-slate-400">
                                    {selectedNode.type === 'END' ? '结束节点无下游连线' : '暂无下游连线，可拖拽端口或下方直接连接'}
                                  </div>
                                ) : (
                                  outgoing.map((edge) => (
                                    <div
                                      key={edge.id}
                                      className="flex items-center justify-between rounded-[6px] border border-border bg-slate-50/70 px-2.5 py-1.5"
                                    >
                                      <button
                                        type="button"
                                        onClick={() => {
                                          setSelectedEdgeId(edge.id);
                                          setSelectedNodeId(null);
                                        }}
                                        className="cursor-pointer truncate text-left text-foreground hover:text-primary"
                                      >
                                        {selectedNode.title} → {titleOf(edge.target)}
                                      </button>
                                      <button
                                        type="button"
                                        onClick={() =>
                                          setGraph((prev) => ({
                                            ...prev,
                                            edges: prev.edges.filter((e) => e.id !== edge.id),
                                          }))
                                        }
                                        className="ml-2 shrink-0 cursor-pointer text-slate-400 hover:text-rose-500"
                                        title="断开连线"
                                      >
                                        ×
                                      </button>
                                    </div>
                                  ))
                                )}

                                {selectedNode.type !== 'END' && connectableTargets.length > 0 ? (
                                  <Select
                                    value=""
                                    onValueChange={(targetId) => {
                                      if (!targetId) return;
                                      const suffix = `${Date.now().toString(36).slice(-4)}${Math.floor(Math.random() * 36).toString(36)}`;
                                      setGraph((prev) => ({
                                        ...prev,
                                        edges: [
                                          ...prev.edges,
                                          {
                                            id: `edge_${suffix}`,
                                            source: selectedNode.id,
                                            target: targetId,
                                          },
                                        ],
                                      }));
                                    }}
                                  >
                                    <SelectTrigger className="w-full">
                                      <SelectValue placeholder="+ 连接到指定下游节点…" />
                                    </SelectTrigger>
                                    <SelectContent>
                                      {connectableTargets.map((t) => (
                                        <SelectItem key={t.id} value={t.id}>
                                          {t.title}
                                        </SelectItem>
                                      ))}
                                    </SelectContent>
                                  </Select>
                                ) : null}
                              </div>

                              <Button
                                type="button"
                                variant="outline"
                                size="sm"
                                className="w-full text-rose-600 hover:bg-rose-50 hover:text-rose-700"
                                onClick={() => {
                                  const removeId = selectedNode.id;
                                  setGraph((prev) => ({
                                    nodes: prev.nodes.filter((n) => n.id !== removeId),
                                    edges: prev.edges.filter((e) => e.source !== removeId && e.target !== removeId),
                                  }));
                                  setSelectedNodeId(null);
                                }}
                              >
                                <IconTrash className="mr-1 size-3.5" stroke={1.8} />
                                删除当前节点
                              </Button>
                            </div>
                          );
                        })()}
                      </>
                    ) : selectedEdge ? (
                      <>
                        <div className="space-y-1">
                          <label className="font-medium text-muted-foreground">上游起点节点</label>
                          <Select
                            value={selectedEdge.source}
                            onValueChange={(nextSource) => {
                              if (!nextSource || nextSource === selectedEdge.target) return;
                              updateSelectedEdge({ source: nextSource });
                            }}
                          >
                            <SelectTrigger className="w-full">
                              <SelectValue />
                            </SelectTrigger>
                            <SelectContent>
                              {graph.nodes
                                .filter((n) => n.type !== 'END' && n.id !== selectedEdge.target)
                                .map((n) => (
                                  <SelectItem key={n.id} value={n.id}>
                                    {n.title}
                                  </SelectItem>
                                ))}
                            </SelectContent>
                          </Select>
                        </div>
                        <div className="space-y-1">
                          <label className="font-medium text-muted-foreground">下游目标节点（随时可改连）</label>
                          <Select
                            value={selectedEdge.target}
                            onValueChange={(nextTarget) => {
                              if (!nextTarget || nextTarget === selectedEdge.source) return;
                              updateSelectedEdge({ target: nextTarget });
                            }}
                          >
                            <SelectTrigger className="w-full">
                              <SelectValue />
                            </SelectTrigger>
                            <SelectContent>
                              {graph.nodes
                                .filter((n) => n.type !== 'START' && n.id !== selectedEdge.source)
                                .map((n) => (
                                  <SelectItem key={n.id} value={n.id}>
                                    {n.title}
                                  </SelectItem>
                                ))}
                            </SelectContent>
                          </Select>
                        </div>
                        <div className="space-y-1">
                          <label className="font-medium text-muted-foreground">分支标签</label>
                          <Input
                            value={selectedEdge.label ?? ''}
                            onChange={(e) => updateSelectedEdge({ label: e.target.value })}
                            placeholder="如：金额大于5000"
                          />
                        </div>
                        <div className="space-y-1">
                          <label className="font-medium text-muted-foreground">分支流转条件</label>
                          <Textarea
                            rows={3}
                            value={selectedEdge.condition ?? ''}
                            onChange={(e) => updateSelectedEdge({ condition: e.target.value })}
                            placeholder="如：#amount > 5000"
                          />
                        </div>
                        <div className="flex items-center justify-between rounded-[6px] border border-border px-2.5 py-2">
                          <span>默认兜底分支</span>
                          <Switch
                            checked={Boolean(selectedEdge.isDefault)}
                            onCheckedChange={(checked) => updateSelectedEdge({ isDefault: checked })}
                          />
                        </div>
                        <Button
                          type="button"
                          variant="outline"
                          size="sm"
                          className="w-full text-rose-600 hover:bg-rose-50 hover:text-rose-700"
                          onClick={() => {
                            const eid = selectedEdge.id;
                            setGraph((prev) => ({
                              ...prev,
                              edges: prev.edges.filter((e) => e.id !== eid),
                            }));
                            setSelectedEdgeId(null);
                          }}
                        >
                          <IconTrash className="mr-1 size-3.5" stroke={1.8} />
                          删除此连线
                        </Button>
                      </>
                    ) : (
                      <>
                        <div className="space-y-1">
                          <label className="font-medium text-muted-foreground">流程名称 *</label>
                          <Input value={processName} onChange={(e) => setProcessName(e.target.value)} />
                        </div>
                        <div className="space-y-1">
                          <label className="font-medium text-muted-foreground">流程编码 *</label>
                          <Input value={processKey} onChange={(e) => setProcessKey(e.target.value)} />
                        </div>
                        <div className="space-y-1">
                          <label className="font-medium text-muted-foreground">所属流程分类</label>
                          <Select
                            value={categoryId != null ? String(categoryId) : '__NONE__'}
                            onValueChange={(v) =>
                              setCategoryId(v && v !== '__NONE__' ? Number(v) : undefined)
                            }
                          >
                            <SelectTrigger className="w-full">
                              <SelectValue placeholder="未指定分类" />
                            </SelectTrigger>
                            <SelectContent>
                              <SelectItem value="__NONE__">未指定分类</SelectItem>
                              {(view?.categories ?? []).map((c) => (
                                <SelectItem key={c.categoryId} value={String(c.categoryId)}>
                                  {c.categoryName}
                                </SelectItem>
                              ))}
                            </SelectContent>
                          </Select>
                        </div>
                        <div className="space-y-1">
                          <label className="font-medium text-muted-foreground">绑定业务表单</label>
                          <Select
                            value={formId || '__NONE__'}
                            onValueChange={(v) => setFormId(v && v !== '__NONE__' ? v : '')}
                          >
                            <SelectTrigger className="w-full">
                              <SelectValue placeholder="不绑定表单" />
                            </SelectTrigger>
                            <SelectContent>
                              <SelectItem value="__NONE__">不绑定表单</SelectItem>
                              {(view?.availableForms ?? []).map((f) => (
                                <SelectItem key={f.formId} value={f.formId}>
                                  {f.formName}
                                </SelectItem>
                              ))}
                            </SelectContent>
                          </Select>
                        </div>
                        <div className="space-y-1">
                          <label className="font-medium text-muted-foreground">流程说明</label>
                          <Textarea
                            rows={3}
                            value={description}
                            onChange={(e) => setDescription(e.target.value)}
                            placeholder="填写适用业务范围与注意事项"
                          />
                        </div>
                      </>
                    )}
                  </div>
                </aside>
              )}
            </div>

            {/* 底部可展开/折叠的流光试跑控制台（ui-vault Run Drawer） */}
            {runDrawerOpen ? (
              <div className="cf-wf-pop flex h-48 shrink-0 flex-col overflow-hidden rounded-[10px] border border-border bg-card text-xs">
                <div className="flex h-10 shrink-0 items-center justify-between border-b border-border bg-slate-50/80 px-3.5">
                  <div className="flex items-center gap-2">
                    <span className="font-semibold text-foreground">流光试跑验证（不影响线上数据）</span>
                    {simResult ? (
                      <Badge tone={simResult.success ? 'success' : 'danger'}>
                        {simResult.success ? '结构合法' : '存在异常'}
                      </Badge>
                    ) : null}
                    {simResult ? (
                      <span className="text-muted-foreground">
                        可达节点 {simResult.reachableNodes} / {simResult.totalNodes}
                      </span>
                    ) : null}
                  </div>
                  <div className="flex items-center gap-1.5">
                    {runAnimation?.running ? (
                      <Button size="xs" variant="destructive" onClick={handleStopSimulation}>
                        <IconPlayerStop className="size-3.5" stroke={2} />
                        <span>停止播放</span>
                      </Button>
                    ) : (
                      <Button
                        size="xs"
                        disabled={simMutation.isPending}
                        onClick={() => simMutation.mutate()}
                      >
                        <IconPlayerPlay className="size-3.5" stroke={2} />
                        <span>执行试跑</span>
                      </Button>
                    )}
                    <button
                      type="button"
                      onClick={() => setRunDrawerOpen(false)}
                      className="grid size-6 cursor-pointer place-items-center rounded-[5px] text-muted-foreground hover:bg-slate-200/70 hover:text-foreground"
                    >
                      <IconChevronDown className="size-4" />
                    </button>
                  </div>
                </div>
                <div className="grid min-h-0 flex-1 grid-cols-1 divide-y divide-border overflow-hidden md:grid-cols-12 md:divide-x md:divide-y-0">
                  <div className="flex flex-col gap-1.5 p-3 md:col-span-4">
                    <label className="font-medium text-muted-foreground">测试表单数据</label>
                    <Textarea
                      value={simVarsText}
                      onChange={(e) => setSimVarsText(e.target.value)}
                      className="min-h-0 flex-1 resize-none font-mono text-xs"
                    />
                  </div>
                  <div className="flex-1 space-y-2 overflow-y-auto p-3 md:col-span-8">
                    {!simResult ? (
                      <div className="flex h-full items-center justify-center text-muted-foreground">
                        点击「执行试跑」或画布底部「流光试跑」，即可在画布上逐节点演示审批流转路径。
                      </div>
                    ) : (
                      <>
                        {(simResult.errors ?? []).map((err, i) => (
                          <div key={`e-${i}`} className="rounded-[6px] bg-rose-50 px-2.5 py-1.5 text-rose-700">
                            错误：{err}
                          </div>
                        ))}
                        {(simResult.warnings ?? []).map((warn, i) => (
                          <div key={`w-${i}`} className="rounded-[6px] bg-amber-50 px-2.5 py-1.5 text-amber-700">
                            告警：{warn}
                          </div>
                        ))}
                        {(simResult.paths ?? []).map((p, idx) => (
                          <div key={`p-${idx}`} className="rounded-[8px] border border-border bg-slate-50/70 p-2.5">
                            <div className="font-semibold text-foreground">命中路径 #{idx + 1}</div>
                            <div className="mt-1.5 flex flex-wrap items-center gap-1.5">
                              {(p.nodeIds ?? []).map((nid, stepIdx) => {
                                const title =
                                  p.nodeTitles?.[stepIdx] ||
                                  graph.nodes.find((n) => n.id === nid)?.title ||
                                  nid;
                                const isActiveStep = runAnimation?.activeNodeId === nid;
                                const isDoneStep = runAnimation?.completedNodeIds.includes(nid);
                                return (
                                  <React.Fragment key={`${nid}-${stepIdx}`}>
                                    <button
                                      type="button"
                                      onClick={() => handleSelectNode(nid)}
                                      className={
                                        isActiveStep
                                          ? 'cursor-pointer rounded-[5px] border border-primary bg-primary px-2 py-0.5 text-[11px] font-medium text-white'
                                          : isDoneStep
                                            ? 'cursor-pointer rounded-[5px] border border-emerald-200 bg-emerald-50 px-2 py-0.5 text-[11px] font-medium text-emerald-700'
                                            : 'cursor-pointer rounded-[5px] border border-border bg-card px-2 py-0.5 text-[11px] text-foreground hover:border-primary/50'
                                      }
                                    >
                                      {title}
                                    </button>
                                    {stepIdx < (p.nodeIds?.length ?? 0) - 1 ? (
                                      <span className="text-slate-400">→</span>
                                    ) : null}
                                  </React.Fragment>
                                );
                              })}
                            </div>
                          </div>
                        ))}
                      </>
                    )}
                  </div>
                </div>
              </div>
            ) : (
              <div className="flex items-center justify-between rounded-[8px] border border-border bg-card px-3 py-1.5 text-xs text-muted-foreground">
                <span>
                  当前流程共 <strong className="font-semibold text-foreground">{graph.nodes.length}</strong> 个节点、
                  <strong className="font-semibold text-foreground">{graph.edges.length}</strong> 条连线 ·{' '}
                  {tab === 'CREW'
                    ? '点击节点卡片可改名、追加下游或配置右侧规则'
                    : '拖入左侧节点自由摆放，按住节点圆点磁吸拉线'}
                </span>
                <button
                  type="button"
                  onClick={() => setRunDrawerOpen(true)}
                  className="inline-flex cursor-pointer items-center gap-1 font-medium text-primary hover:underline"
                >
                  <span>展开试跑控制台</span>
                  <IconChevronUp className="size-3.5" />
                </button>
              </div>
            )}
          </div>
        ) : (
          <div className="flex h-full min-h-0 flex-col overflow-hidden rounded-[8px] border border-border bg-card">
            <div className="flex flex-wrap items-center justify-between gap-2 border-b border-border bg-slate-50/70 px-4 py-2.5 text-xs">
              <div className="flex items-center gap-2">
                <span className="font-semibold text-foreground">配置节点：</span>
                <Select
                  value={permNodeKey}
                  onValueChange={(v) => {
                    if (v) setPermNodeKey(v);
                  }}
                >
                  <SelectTrigger className="w-52">
                    <SelectValue placeholder="选择配置节点" />
                  </SelectTrigger>
                  <SelectContent>
                    {permissionNodes.map((n) => (
                      <SelectItem key={n.nodeKey} value={n.nodeKey}>
                        {n.label}
                      </SelectItem>
                    ))}
                  </SelectContent>
                </Select>
              </div>
              <span className="text-muted-foreground">
                当前绑定表单：{activeFormObj?.formName || '未绑定（请先在画布右侧属性面板选择表单）'}
              </span>
            </div>

            <div className="flex-1 overflow-auto p-4">
              {formLeafFields.length === 0 ? (
                <div className="py-12 text-center text-xs text-muted-foreground">
                  当前未绑定含字段的表单，请先在「画布编排」右侧选择关联表单
                </div>
              ) : (
                <table className="w-full border-collapse text-left text-xs">
                  <thead>
                    <tr className="border-b border-border bg-slate-50 text-muted-foreground">
                      <th className="px-3 py-2 font-medium">字段名称</th>
                      <th className="px-3 py-2 font-medium">字段标识</th>
                      <th className="px-3 py-2 font-medium">类型</th>
                      <th className="px-3 py-2 text-center font-medium">可见</th>
                      <th className="px-3 py-2 text-center font-medium">可编辑</th>
                      <th className="px-3 py-2 text-center font-medium">必填</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-border/70">
                    {formLeafFields.map((field) => {
                      const p = getPerm(permNodeKey, field.id);
                      return (
                        <tr key={field.id} className="hover:bg-slate-50/60">
                          <td className="px-3 py-2.5 font-medium text-foreground">
                            {field.label || field.id}
                          </td>
                          <td className="px-3 py-2.5 text-muted-foreground">{field.id}</td>
                          <td className="px-3 py-2.5">
                            <Badge tone="neutral">{labelOf(field.type || 'text', FORM_FIELD_TYPE_LABELS)}</Badge>
                          </td>
                          <td className="px-3 py-2.5 text-center">
                            <Switch
                              checked={p.visibleFlag}
                              onCheckedChange={(v) => setPerm(permNodeKey, field.id, { visibleFlag: v })}
                            />
                          </td>
                          <td className="px-3 py-2.5 text-center">
                            <Switch
                              checked={p.editableFlag}
                              disabled={!p.visibleFlag}
                              onCheckedChange={(v) => setPerm(permNodeKey, field.id, { editableFlag: v })}
                            />
                          </td>
                          <td className="px-3 py-2.5 text-center">
                            <Switch
                              checked={Boolean(p.requiredFlag)}
                              disabled={!p.visibleFlag || !p.editableFlag}
                              onCheckedChange={(v) => setPerm(permNodeKey, field.id, { requiredFlag: v })}
                            />
                          </td>
                        </tr>
                      );
                    })}
                  </tbody>
                </table>
              )}
            </div>
          </div>
        )}
      </div>
    </div>
  );
}

export default ProcessDesignerPage;
