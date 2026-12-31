import * as React from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useNavigate, useSearchParams } from 'react-router-dom';
import {
  IconArrowLeft,
  IconCheck,
  IconDeviceFloppy,
  IconGripVertical,
  IconLoader2,
  IconPlayerPlay,
  IconRocket,
  IconShieldCheck,
} from '@tabler/icons-react';
import { Menubar, MenubarButton, MenubarGroup, MenubarSeparator } from '@/components/ui/menubar';
import { ResizableSplit } from '@/components/ui/resizable';
import { SegmentedControl } from '@/components/ui/segmented-control';
import { Button } from '@/components/ui/button';
import { Badge } from '@/components/ui/badge';
import { Input } from '@/components/ui/input';
import { Textarea } from '@/components/ui/textarea';
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from '@/components/ui/select';
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
} from '@/components/ui/dialog';
import { Alert, AlertDescription } from '@/components/ui/alert';
import { DecisionTable } from '@/components/ui/decision-table';
import { toast } from '@/components/ui/toast';
import { flattenFormItems } from '@/components/patterns/workflow';
import {
  getCategoryTree,
  getFormDetail,
  listForms,
  loadDesigner,
  publishDesigner,
  saveDesignerDraft,
  validateDesignerGraph,
} from '@/services/workflow';
import type {
  NodeFieldPermissionItem,
  SimulationResultVO,
  ValidationResultVO,
  WorkflowGraphDsl,
  WorkflowNodeType,
} from '@/services/workflow/types';
import {
  NODE_TYPE_METAS,
  autoLayoutGraph,
  buildDecisionTableData,
  checkSimpleModeCompatible,
  createDefaultGraph,
  createNode,
  deleteNodeAndRelink,
  genId,
  insertNodeOnEdge,
} from './_components/designer/designerUtils';
import { SimpleFlowCanvas, renderNodeIcon } from './_components/designer/SimpleFlowCanvas';
import { PALETTE_NODE_MIME, ProXyFlowCanvas } from './_components/designer/ProXyFlowCanvas';
import { FieldPermissionMatrix } from './_components/designer/FieldPermissionMatrix';
import { NodeInspectorPanel, type DesignerMetaState } from './_components/designer/NodeInspectorPanel';
import { SimulationDock } from './_components/designer/SimulationDock';

type DesignerMode = 'SIMPLE' | 'PRO' | 'PERMS' | 'DMN';

export default function ProcessDesignerPage() {
  const navigate = useNavigate();
  const queryClient = useQueryClient();
  const [searchParams, setSearchParams] = useSearchParams();
  const definitionId = searchParams.get('id') || searchParams.get('definitionId') || '';

  const [mode, setMode] = React.useState<DesignerMode>('SIMPLE');
  const [graph, setGraph] = React.useState<WorkflowGraphDsl>(() => createDefaultGraph());
  const [fieldPermissions, setFieldPermissions] = React.useState<NodeFieldPermissionItem[]>([]);
  const [meta, setMeta] = React.useState<DesignerMetaState>({
    processName: '新建审批流程',
    processKey: `wf_${Date.now().toString(36)}`,
    startPermType: 'ALL',
    startPermTargets: [],
  });
  const [selectedNodeId, setSelectedNodeId] = React.useState<string | null>(null);
  const [selectedEdgeId, setSelectedEdgeId] = React.useState<string | null>(null);
  const [dirty, setDirty] = React.useState(false);

  const [validationResult, setValidationResult] = React.useState<ValidationResultVO | null>(null);
  const [simOpen, setSimOpen] = React.useState(false);
  const [simResult, setSimResult] = React.useState<SimulationResultVO | null>(null);
  const [simPlayIndex, setSimPlayIndex] = React.useState<number>(-1);
  const [simReplaySeed, setSimReplaySeed] = React.useState<number>(0);

  // 仿真逐节点流光播放：每步 480ms 顺序点亮连线与节点，结束后保持全路径高亮
  const simOrderedNodeIds = React.useMemo(() => {
    if (!simResult) return [];
    const fromSteps = simResult.steps.map((s) => s.nodeId).filter(Boolean);
    if (fromSteps.length > 0) return fromSteps;
    return simResult.visitedNodeIds ?? [];
  }, [simResult]);

  React.useEffect(() => {
    if (!simResult || simOrderedNodeIds.length === 0) {
      setSimPlayIndex(-1);
      return;
    }
    setSimPlayIndex(0);
    let step = 0;
    const timer = window.setInterval(() => {
      step += 1;
      if (step >= simOrderedNodeIds.length) {
        setSimPlayIndex(-1);
        window.clearInterval(timer);
      } else {
        setSimPlayIndex(step);
      }
    }, 480);
    return () => window.clearInterval(timer);
  }, [simResult, simOrderedNodeIds, simReplaySeed]);

  const simPlayback = React.useMemo(() => {
    if (!simResult) {
      return {
        highlightedNodeIds: [] as string[],
        highlightedEdgeIds: [] as string[],
        activeNodeId: null as string | null,
        activeEdgeId: null as string | null,
        hasResult: false,
      };
    }
    if (simPlayIndex < 0) {
      return {
        highlightedNodeIds: simResult.visitedNodeIds ?? simOrderedNodeIds,
        highlightedEdgeIds: simResult.visitedEdgeIds ?? [],
        activeNodeId: null,
        activeEdgeId: null,
        hasResult: true,
      };
    }
    const doneNodes = simOrderedNodeIds.slice(0, simPlayIndex);
    const currentNode = simOrderedNodeIds[simPlayIndex] ?? null;
    const prevNode = simPlayIndex > 0 ? simOrderedNodeIds[simPlayIndex - 1] : null;
    const doneNodeSet = new Set(doneNodes);
    const doneEdges = graph.edges
      .filter((e) => doneNodeSet.has(e.source) && doneNodeSet.has(e.target))
      .map((e) => e.id);
    const activeEdge =
      prevNode && currentNode
        ? (graph.edges.find((e) => e.source === prevNode && e.target === currentNode)?.id ?? null)
        : null;
    return {
      highlightedNodeIds: doneNodes,
      highlightedEdgeIds: doneEdges,
      activeNodeId: currentNode,
      activeEdgeId: activeEdge,
      hasResult: true,
    };
  }, [graph.edges, simOrderedNodeIds, simPlayIndex, simResult]);

  const [publishOpen, setPublishOpen] = React.useState(false);
  const [semVer, setSemVer] = React.useState('1.0.0');
  const [changeType, setChangeType] = React.useState<'major' | 'minor' | 'patch'>('minor');
  const [changeLog, setChangeLog] = React.useState('');

  const loadQuery = useQuery({
    queryKey: ['workflow', 'designer', definitionId],
    queryFn: () => loadDesigner(definitionId),
    enabled: Boolean(definitionId),
  });

  const categoriesQuery = useQuery({
    queryKey: ['workflow', 'categories'],
    queryFn: getCategoryTree,
    staleTime: 60_000,
  });

  const formsQuery = useQuery({
    queryKey: ['workflow', 'forms', 'designer-options'],
    queryFn: () => listForms({ pageNum: 1, pageSize: 200 }),
    staleTime: 60_000,
  });

  const formDetailQuery = useQuery({
    queryKey: ['workflow', 'form-detail', meta.formId],
    queryFn: () => getFormDetail(meta.formId!),
    enabled: Boolean(meta.formId),
  });

  React.useEffect(() => {
    const data = loadQuery.data;
    if (!data) return;
    setGraph(data.graph?.nodes?.length ? data.graph : createDefaultGraph());
    setFieldPermissions(data.fieldPermissions ?? []);
    setMeta({
      processName: data.processName,
      processKey: data.processKey,
      categoryId: data.categoryId,
      businessType: data.businessType,
      description: data.description,
      formId: data.formId,
      startPermType: data.startPermType ?? 'ALL',
      startPermTargets: data.startPermTargets ?? [],
    });
    if (data.semanticVersion) {
      const parts = data.semanticVersion.split('.').map(Number);
      if (parts.length === 3 && parts.every(Number.isFinite)) {
        setSemVer(`${parts[0]}.${parts[1] + 1}.0`);
      }
    }
    setDirty(false);
  }, [loadQuery.data]);

  const activeFormSchema = formDetailQuery.data?.schema ?? loadQuery.data?.formSchema ?? null;
  const flatFormFields = React.useMemo(() => flattenFormItems(activeFormSchema?.items), [activeFormSchema]);

  const buildSavePayload = React.useCallback(
    () => ({
      definitionId: definitionId || undefined,
      processKey: meta.processKey.trim(),
      processName: meta.processName.trim() || '未命名流程',
      categoryId: meta.categoryId,
      businessType: meta.businessType,
      description: meta.description,
      startPermType: meta.startPermType,
      startPermTargets: meta.startPermTargets,
      formId: meta.formId,
      graph: { ...graph, preferredMode: mode === 'PRO' ? ('PRO' as const) : ('SIMPLE' as const) },
      fieldPermissions,
    }),
    [definitionId, fieldPermissions, graph, meta, mode],
  );

  const saveMutation = useMutation({
    mutationFn: () => saveDesignerDraft(buildSavePayload()),
    onSuccess: (saved) => {
      setDirty(false);
      toast.success('流程草稿已保存');
      if (!definitionId && saved.definitionId) {
        setSearchParams({ id: saved.definitionId }, { replace: true });
      }
      void queryClient.invalidateQueries({ queryKey: ['workflow', 'definitions'] });
    },
  });

  const validateMutation = useMutation({
    mutationFn: () => validateDesignerGraph({ graph, formId: meta.formId }),
    onSuccess: (res) => {
      setValidationResult(res);
      if (res.valid) {
        toast.success(`静态拓扑预检通过${res.warnings.length > 0 ? `（${res.warnings.length} 条建议）` : ''}`);
      } else {
        toast.error(`发现 ${res.errors.length} 项结构错误，请点击下方清单定位修复`);
      }
    },
  });

  const publishMutation = useMutation({
    mutationFn: async () => {
      let targetDefId = definitionId;
      if (!targetDefId) {
        const saved = await saveDesignerDraft(buildSavePayload());
        targetDefId = saved.definitionId;
        setSearchParams({ id: targetDefId }, { replace: true });
      }
      return publishDesigner({
        definitionId: targetDefId,
        semanticVersion: semVer.trim() || '1.0.0',
        changeType,
        changeLog: changeLog.trim() || '发布新版本',
        draftPayload: buildSavePayload(),
      });
    },
    onSuccess: (res) => {
      setDirty(false);
      setPublishOpen(false);
      toast.success(`已发布线上版本 v${res.versionNo} (${res.semanticVersion})`);
      void queryClient.invalidateQueries({ queryKey: ['workflow'] });
    },
  });

  // Ctrl+S 快捷保存
  React.useEffect(() => {
    const onKey = (e: KeyboardEvent) => {
      if ((e.ctrlKey || e.metaKey) && e.key.toLowerCase() === 's') {
        e.preventDefault();
        if (!saveMutation.isPending) saveMutation.mutate();
      }
    };
    window.addEventListener('keydown', onKey);
    return () => window.removeEventListener('keydown', onKey);
  }, [saveMutation]);

  const handleModeChange = (next: string) => {
    const target = next as DesignerMode;
    if (target === 'SIMPLE') {
      const check = checkSimpleModeCompatible(graph);
      if (!check.compatible) {
        toast.warning(check.reason || '当前复杂拓扑仅支持在专业画布模式下编辑');
        return;
      }
    }
    setMode(target);
  };

  const handleAddNodeFromPalette = (type: WorkflowNodeType) => {
    if (type === 'START' && graph.nodes.some((n) => n.type === 'START')) {
      toast.warning('流程只能包含一个开始节点');
      return;
    }
    if (mode === 'SIMPLE') {
      const endNode = graph.nodes.find((n) => n.type === 'END');
      const lastEdge = endNode ? graph.edges.find((e) => e.target === endNode.id) : graph.edges[graph.edges.length - 1];
      if (lastEdge) {
        const res = insertNodeOnEdge(graph, lastEdge.id, type);
        setGraph(res.graph);
        setSelectedNodeId(res.newNode.id);
        setSelectedEdgeId(null);
        setDirty(true);
        return;
      }
    }
    const created = createNode(type, 320 + Math.round(Math.random() * 140), 180 + graph.nodes.length * 40);
    setGraph((prev) => ({ ...prev, nodes: [...prev.nodes, created] }));
    setSelectedNodeId(created.id);
    setSelectedEdgeId(null);
    setDirty(true);
  };

  const handleDropNewNode = (type: WorkflowNodeType, position: { x: number; y: number }) => {
    if (type === 'START' && graph.nodes.some((n) => n.type === 'START')) {
      toast.warning('流程只能包含一个开始节点');
      return;
    }
    const created = createNode(type, position.x, position.y);
    setGraph((prev) => ({ ...prev, nodes: [...prev.nodes, created] }));
    setSelectedNodeId(created.id);
    setSelectedEdgeId(null);
    setDirty(true);
  };

  const handleAddGatewayBranch = (gatewayId: string) => {
    const outEdges = graph.edges.filter((e) => e.source === gatewayId);
    const defaultEdge = outEdges.find((e) => e.isDefault) ?? outEdges[outEdges.length - 1];
    const targetId = defaultEdge?.target ?? graph.nodes.find((n) => n.type === 'END')?.id;
    if (!targetId) return;
    const branchNode = createNode('APPROVAL', 360, 260);
    branchNode.title = `条件分支 ${outEdges.length}`;
    const newBranchEdge = {
      id: genId('edge'),
      source: gatewayId,
      target: branchNode.id,
      label: `条件 ${outEdges.length}`,
      priority: outEdges.length,
      isDefault: false,
      conditionGroup: { logic: 'AND' as const, rules: [] },
    };
    const joinEdge = { id: genId('edge'), source: branchNode.id, target: targetId, priority: 1 };
    setGraph(
      autoLayoutGraph({
        ...graph,
        nodes: [...graph.nodes, branchNode],
        edges: [...graph.edges, newBranchEdge, joinEdge],
      }),
    );
    setSelectedEdgeId(newBranchEdge.id);
    setSelectedNodeId(null);
    setDirty(true);
  };

  const selectedNode = graph.nodes.find((n) => n.id === selectedNodeId) ?? null;
  const selectedEdge = graph.edges.find((e) => e.id === selectedEdgeId) ?? null;

  const fieldLabelMap = React.useMemo(() => {
    const map: Record<string, string> = {};
    for (const f of flatFormFields) map[f.id] = f.label;
    return map;
  }, [flatFormFields]);

  const dmnData = React.useMemo(() => buildDecisionTableData(graph, fieldLabelMap), [fieldLabelMap, graph]);

  return (
    <div className="flex h-[calc(100vh-88px)] min-h-[620px] flex-col overflow-hidden rounded-[12px] border border-border bg-card">
      <Menubar>
        <MenubarGroup>
          <Button type="button" variant="ghost" size="icon" className="size-8" onClick={() => navigate('/workflow/definitions')}>
            <IconArrowLeft className="size-4" />
          </Button>
          <div className="min-w-0">
            <div className="flex items-center gap-2">
              <span className="max-w-[200px] truncate text-[13px] font-semibold text-foreground">
                {meta.processName}
              </span>
              {loadQuery.data?.semanticVersion ? (
                <Badge tone="neutral" className="h-5 font-mono text-[10px]">
                  v{loadQuery.data.versionNo} · {loadQuery.data.semanticVersion}
                </Badge>
              ) : null}
              {dirty ? (
                <Badge tone="neutral" className="h-5 bg-amber-500/12 text-[10px] text-amber-700">
                  未保存
                </Badge>
              ) : null}
            </div>
          </div>
        </MenubarGroup>

        <SegmentedControl
          value={mode}
          onChange={handleModeChange}
          options={[
            { value: 'SIMPLE', label: '极简流' },
            { value: 'PRO', label: '专业画布' },
            { value: 'PERMS', label: '字段权限矩阵' },
            { value: 'DMN', label: '条件决策表' },
          ]}
        />

        <MenubarGroup>
          <MenubarButton onClick={() => validateMutation.mutate()} disabled={validateMutation.isPending}>
            <IconShieldCheck className="size-3.5" />
            <span>拓扑预检</span>
          </MenubarButton>
          <MenubarButton active={simOpen} onClick={() => setSimOpen((v) => !v)}>
            <IconPlayerPlay className="size-3.5" />
            <span>仿真试跑</span>
          </MenubarButton>
          <MenubarSeparator />
          <MenubarButton shortcut="⌘S" onClick={() => saveMutation.mutate()} disabled={saveMutation.isPending}>
            {saveMutation.isPending ? <IconLoader2 className="size-3.5 animate-spin" /> : <IconDeviceFloppy className="size-3.5" />}
            <span>保存草稿</span>
          </MenubarButton>
          <Button type="button" size="sm" className="h-8 px-3 text-xs" onClick={() => setPublishOpen(true)}>
            <IconRocket className="mr-1.5 size-3.5" />
            发布上线
          </Button>
        </MenubarGroup>
      </Menubar>

      {validationResult && (!validationResult.valid || validationResult.warnings.length > 0) ? (
        <div className="border-b border-border bg-muted/20 px-4 py-2">
          <Alert variant={validationResult.valid ? 'warning' : 'error'}>
            <AlertDescription className="flex flex-wrap items-center gap-2 text-xs">
              {validationResult.errors.map((err, i) => (
                <button
                  key={`e_${i}`}
                  type="button"
                  onClick={() => err.nodeId && setSelectedNodeId(err.nodeId)}
                  className="underline decoration-dotted"
                >
                  [错误] {err.message}
                </button>
              ))}
              {validationResult.warnings.map((w, i) => (
                <span key={`w_${i}`}>[建议] {w.message}</span>
              ))}
            </AlertDescription>
          </Alert>
        </div>
      ) : null}

      <div className="flex min-h-0 flex-1 flex-col">
        {mode === 'PERMS' ? (
          <FieldPermissionMatrix
            formSchema={activeFormSchema}
            nodes={graph.nodes}
            permissions={fieldPermissions}
            onChange={(next) => {
              setFieldPermissions(next);
              setDirty(true);
            }}
          />
        ) : mode === 'DMN' ? (
          <div className="flex-1 overflow-auto p-5">
            <DecisionTable
              columns={dmnData.columns}
              rows={dmnData.rows}
              onRowClick={(row) => {
                setMode('SIMPLE');
                setSelectedNodeId(null);
                setSelectedEdgeId(row.id);
              }}
            />
          </div>
        ) : (
          <ResizableSplit
            defaultLeftWidth={232}
            defaultRightWidth={340}
            left={
              <div className="flex h-full flex-col overflow-y-auto p-3">
                <div className="mb-2 text-[11px] font-semibold uppercase tracking-wider text-muted-foreground">
                  {mode === 'PRO' ? '13 类正交节点库（点击或拖拽至画布）' : '13 类正交节点库（点击追加）'}
                </div>
                <div className="space-y-1.5">
                  {NODE_TYPE_METAS.filter((m) => m.type !== 'START').map((m) => (
                    <button
                      key={m.type}
                      type="button"
                      draggable={mode === 'PRO'}
                      onDragStart={(e) => {
                        e.dataTransfer.setData(PALETTE_NODE_MIME, m.type);
                        e.dataTransfer.effectAllowed = 'copy';
                      }}
                      onClick={() => handleAddNodeFromPalette(m.type)}
                      className="group flex w-full items-center gap-2 rounded-[9px] border border-border bg-card px-2.5 py-2 text-left transition-all duration-150 hover:border-primary/45 hover:bg-muted/40 hover:shadow-xs active:scale-[0.985]"
                    >
                      <span className={`flex size-6 shrink-0 items-center justify-center rounded-[6px] border ${m.toneClass}`}>
                        {renderNodeIcon(m.type)}
                      </span>
                      <div className="min-w-0 flex-1">
                        <div className="truncate text-xs font-medium text-foreground">{m.label}</div>
                        <div className="truncate text-[10px] text-muted-foreground">{m.shortDesc}</div>
                      </div>
                      {mode === 'PRO' ? (
                        <IconGripVertical className="size-3.5 shrink-0 text-muted-foreground/50 transition-colors group-hover:text-primary" />
                      ) : null}
                    </button>
                  ))}
                </div>

                <div className="mt-4 border-t border-border pt-3">
                  <div className="mb-1.5 flex items-center justify-between text-[11px] font-semibold text-muted-foreground">
                    <span>绑定表单字段 ({flatFormFields.length})</span>
                    {meta.formId ? (
                      <button
                        type="button"
                        className="text-primary hover:underline"
                        onClick={() => navigate(`/workflow/forms?design=${encodeURIComponent(meta.formId!)}`)}
                      >
                        编辑表单
                      </button>
                    ) : null}
                  </div>
                  <div className="space-y-1">
                    {flatFormFields.slice(0, 12).map((f) => (
                      <div key={f.id} className="flex items-center justify-between rounded bg-muted/35 px-2 py-1 text-[11px]">
                        <span className="truncate text-foreground">{f.label}</span>
                        <span className="font-mono text-[10px] text-muted-foreground">{f.id}</span>
                      </div>
                    ))}
                  </div>
                </div>
              </div>
            }
            center={
              mode === 'SIMPLE' ? (
                <SimpleFlowCanvas
                  graph={graph}
                  selectedNodeId={selectedNodeId}
                  selectedEdgeId={selectedEdgeId}
                  highlightedNodeIds={simPlayback.highlightedNodeIds}
                  highlightedEdgeIds={simPlayback.highlightedEdgeIds}
                  activeNodeId={simPlayback.activeNodeId}
                  activeEdgeId={simPlayback.activeEdgeId}
                  hasSimulationResult={simPlayback.hasResult}
                  onSelectNode={(id) => {
                    setSelectedEdgeId(null);
                    setSelectedNodeId(id);
                  }}
                  onSelectEdge={(id) => {
                    setSelectedNodeId(null);
                    setSelectedEdgeId(id);
                  }}
                  onInsertOnEdge={(edgeId, type) => {
                    const res = insertNodeOnEdge(graph, edgeId, type);
                    setGraph(res.graph);
                    setSelectedNodeId(res.newNode.id);
                    setSelectedEdgeId(null);
                    setDirty(true);
                  }}
                  onDeleteNode={(id) => {
                    setGraph(deleteNodeAndRelink(graph, id));
                    if (selectedNodeId === id) setSelectedNodeId(null);
                    setDirty(true);
                  }}
                  onAddGatewayBranch={handleAddGatewayBranch}
                />
              ) : (
                <ProXyFlowCanvas
                  graph={graph}
                  selectedNodeId={selectedNodeId}
                  selectedEdgeId={selectedEdgeId}
                  highlightedNodeIds={simPlayback.highlightedNodeIds}
                  highlightedEdgeIds={simPlayback.highlightedEdgeIds}
                  activeNodeId={simPlayback.activeNodeId}
                  activeEdgeId={simPlayback.activeEdgeId}
                  hasSimulationResult={simPlayback.hasResult}
                  onChange={(next) => {
                    setGraph(next);
                    setDirty(true);
                  }}
                  onSelectNode={setSelectedNodeId}
                  onSelectEdge={setSelectedEdgeId}
                  onDropNewNode={handleDropNewNode}
                  onDeleteNode={(id) => {
                    setGraph(deleteNodeAndRelink(graph, id));
                    if (selectedNodeId === id) setSelectedNodeId(null);
                    setDirty(true);
                  }}
                  onAutoLayout={() => {
                    setGraph((prev) => autoLayoutGraph(prev));
                    setDirty(true);
                  }}
                />
              )
            }
            right={
              <NodeInspectorPanel
                meta={meta}
                onMetaChange={(patch) => {
                  setMeta((prev) => ({ ...prev, ...patch }));
                  setDirty(true);
                }}
                graph={graph}
                onGraphChange={(next) => {
                  setGraph(next);
                  setDirty(true);
                }}
                selectedNode={selectedNode}
                selectedEdge={selectedEdge}
                formSchema={activeFormSchema}
                categories={categoriesQuery.data ?? []}
                forms={formsQuery.data?.items ?? []}
                businessTypes={loadQuery.data?.businessTypes ?? []}
                onDeleteEdge={(edgeId) => {
                  setGraph((prev) => ({ ...prev, edges: prev.edges.filter((e) => e.id !== edgeId) }));
                  setSelectedEdgeId(null);
                  setDirty(true);
                }}
              />
            }
          />
        )}

        <SimulationDock
          open={simOpen}
          onClose={() => setSimOpen(false)}
          definitionId={definitionId || undefined}
          graph={graph}
          formSchema={activeFormSchema}
          activeStepIndex={simPlayIndex}
          onReplay={() => setSimReplaySeed((s) => s + 1)}
          onResult={setSimResult}
        />
      </div>

      <Dialog open={publishOpen} onOpenChange={setPublishOpen}>
        <DialogContent className="max-w-md">
          <DialogHeader>
            <DialogTitle>发布流程新版本</DialogTitle>
            <DialogDescription>发布前将自动执行后端拓扑静态预检，生成不可变版本快照</DialogDescription>
          </DialogHeader>
          <div className="space-y-3">
            <div className="grid grid-cols-2 gap-3">
              <div className="space-y-1">
                <label className="text-xs font-medium">语义版本号</label>
                <Input value={semVer} onChange={(e) => setSemVer(e.target.value)} className="font-mono" />
              </div>
              <div className="space-y-1">
                <label className="text-xs font-medium">变更级别</label>
                <Select value={changeType} onValueChange={(v) => setChangeType(v as 'major' | 'minor' | 'patch')}>
                  <SelectTrigger>
                    <SelectValue />
                  </SelectTrigger>
                  <SelectContent>
                    <SelectItem value="patch">修复微调 (patch)</SelectItem>
                    <SelectItem value="minor">常规迭代 (minor)</SelectItem>
                    <SelectItem value="major">重大架构变更 (major)</SelectItem>
                  </SelectContent>
                </Select>
              </div>
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium">版本发布说明</label>
              <Textarea
                rows={3}
                value={changeLog}
                onChange={(e) => setChangeLog(e.target.value)}
                placeholder="简述本次节点、条件或表单权限的变更内容…"
              />
            </div>
          </div>
          <DialogFooter>
            <Button type="button" variant="outline" size="sm" onClick={() => setPublishOpen(false)}>
              取消
            </Button>
            <Button type="button" size="sm" disabled={publishMutation.isPending} onClick={() => publishMutation.mutate()}>
              {publishMutation.isPending ? (
                <IconLoader2 className="mr-1.5 size-3.5 animate-spin" />
              ) : (
                <IconCheck className="mr-1.5 size-3.5" />
              )}
              确认发布
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>
    </div>
  );
}
