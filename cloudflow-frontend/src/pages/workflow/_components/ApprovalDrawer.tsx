import * as React from 'react';
import { useNavigate } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  IconArrowBackUp,
  IconBellRinging,
  IconCheck,
  IconClock,
  IconExternalLink,
  IconFileDescription,
  IconMessageForward,
  IconPaperclip,
  IconPlayerPause,
  IconPlayerPlay,
  IconPlayerStop,
  IconUserMinus,
  IconUserPlus,
  IconUserShare,
} from '@tabler/icons-react';
import {
  addSignApprovalTask,
  approveApprovalTask,
  consultApprovalTask,
  getApprovalWorkspaceView,
  rejectApprovalTask,
  removeSignApprovalTask,
  terminateApprovalInstance,
  transferApprovalTask,
  urgeApprovalTask,
  withdrawApprovalInstance,
  type FlowchartData,
} from '@/services/workflow/approvals';
import { pauseProcessInstance, resumeProcessInstance } from '@/services/workflow/monitor';
import { Badge, type BadgeTone } from '@/components/ui/badge';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { UnifiedOrgPicker } from '@/components/patterns/org-picker/UnifiedOrgPicker';
import { Popover, PopoverContent, PopoverTrigger } from '@/components/ui/popover';
import {
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
} from '@/components/ui/select';
import { WORKFLOW_REJECT_STRATEGY_LABELS, labelOf } from '@/lib/enum-labels';
import {
  Sheet,
  SheetContent,
  SheetDescription,
  SheetFooter,
  SheetHeader,
  SheetTitle,
} from '@/components/ui/sheet';
import { Skeleton } from '@/components/ui/skeleton';
import { Tabs, TabsContent, TabsList, TabsTrigger } from '@/components/ui/tabs';
import { TraceWaterfall, type TraceWaterfallSpan } from '@/components/ui/trace-waterfall';
import { toast } from '@/components/ui/toast';
import { FormSchemaRenderer } from './FormSchemaRenderer';
import {
  autoLayoutGraph,
  ProcessGraphCanvas,
  type DesignerGraphModel,
} from './ProcessGraphCanvas';

function priorityMeta(priority?: string): { label: string; tone: BadgeTone } {
  const p = (priority || 'NORMAL').toUpperCase();
  if (p === 'URGENT') return { label: '紧急', tone: 'danger' };
  if (p === 'HIGH') return { label: '高优', tone: 'warning' };
  if (p === 'LOW') return { label: '低', tone: 'neutral' };
  return { label: '普通', tone: 'info' };
}

function statusMeta(status?: string): { label: string; tone: BadgeTone } {
  const s = (status || '').toUpperCase();
  switch (s) {
    case 'TODO':
    case 'RUNNING':
    case 'APPROVING':
      return { label: '审批中', tone: 'info' };
    case 'SUSPENDED':
    case 'PAUSED':
      return { label: '已挂起', tone: 'warning' };
    case 'APPROVED':
    case 'COMPLETED':
    case 'APPROVE':
    case 'PASS':
      return { label: '已通过', tone: 'success' };
    case 'REJECTED':
    case 'REJECT':
      return { label: '已驳回', tone: 'danger' };
    case 'CANCELLED':
    case 'TERMINATED':
    case 'WITHDRAWN':
      return { label: '已终止/撤回', tone: 'neutral' };
    default:
      return { label: status || '-', tone: 'neutral' };
  }
}

function actionLabel(action?: string): string {
  switch ((action || '').toUpperCase()) {
    case 'START':
    case 'SUBMIT':
      return '发起申请';
    case 'APPROVE':
    case 'PASS':
      return '审批通过';
    case 'REJECT':
      return '驳回';
    case 'DELEGATE':
    case 'TRANSFER':
      return '转办';
    case 'CONSULT':
      return '委派征询';
    case 'ADD_SIGN':
      return '加签';
    case 'REMOVE_SIGN':
      return '减签';
    case 'RECALL':
    case 'WITHDRAW':
      return '撤回';
    case 'TERMINATE':
      return '终止';
    default:
      return action || '处理';
  }
}

function formatElapsed(seconds?: number): string {
  if (seconds == null || seconds < 0) return '-';
  if (seconds < 60) return `${seconds}秒`;
  if (seconds < 3600) return `${Math.round(seconds / 60)}分钟`;
  if (seconds < 86400) return `${(seconds / 3600).toFixed(1)}小时`;
  return `${(seconds / 86400).toFixed(1)}天`;
}

function flowchartToGraph(flowchart?: FlowchartData | null): DesignerGraphModel | null {
  if (!flowchart || !Array.isArray(flowchart.nodes) || flowchart.nodes.length === 0) return null;
  const hasCoords = flowchart.nodes.some((n) => typeof n.x === 'number' && typeof n.y === 'number');
  const rawModel: DesignerGraphModel = {
    nodes: flowchart.nodes.map((n, idx) => ({
      id: n.id,
      type: (n.type || 'APPROVAL').toUpperCase(),
      title: n.label || n.id,
      x: typeof n.x === 'number' ? n.x : 60 + idx * 220,
      y: typeof n.y === 'number' ? n.y : 100,
      status: n.status,
    })),
    edges: (flowchart.edges ?? []).map((e, idx) => ({
      id: e.id || `edge_${idx}`,
      source: e.source,
      target: e.target,
      label: e.label,
      isDefault: e.isDefault,
      status: e.status,
    })),
  };
  return hasCoords ? rawModel : autoLayoutGraph(rawModel);
}

export interface ApprovalDrawerProps {
  open: boolean;
  instanceId?: string | null;
  taskId?: string | null;
  readOnly?: boolean;
  adminIntervene?: boolean;
  onClose: () => void;
  onActionSuccess?: () => void;
}

export function ApprovalDrawer({
  open,
  instanceId,
  taskId,
  readOnly = false,
  adminIntervene = false,
  onClose,
  onActionSuccess,
}: ApprovalDrawerProps) {
  const navigate = useNavigate();
  const queryClient = useQueryClient();

  const [comment, setComment] = React.useState('');
  const [editableDraft, setEditableDraft] = React.useState<Record<string, unknown>>({});
  const [rejectOpen, setRejectOpen] = React.useState(false);
  const [rejectNodeKey, setRejectNodeKey] = React.useState('');
  const [rejectStrategy, setRejectStrategy] = React.useState('TO_START');
  const [transferOpen, setTransferOpen] = React.useState(false);
  const [transferUserId, setTransferUserId] = React.useState('');
  const [consultOpen, setConsultOpen] = React.useState(false);
  const [consultUserId, setConsultUserId] = React.useState('');
  const [addSignOpen, setAddSignOpen] = React.useState(false);
  const [addSignMode, setAddSignMode] = React.useState<'BEFORE' | 'AFTER' | 'PARALLEL'>('PARALLEL');
  const [addSignUserIds, setAddSignUserIds] = React.useState('');
  const [removeSignOpen, setRemoveSignOpen] = React.useState(false);
  const [removeSignUserIds, setRemoveSignUserIds] = React.useState('');

  const detailQuery = useQuery({
    queryKey: ['workflow', 'approval-view', instanceId, taskId],
    queryFn: () => getApprovalWorkspaceView(instanceId!, taskId),
    enabled: open && Boolean(instanceId),
  });

  const view = detailQuery.data;

  React.useEffect(() => {
    if (view?.formView?.formData) {
      setEditableDraft(view.formView.formData);
    } else {
      setEditableDraft({});
    }
    setComment('');
    setRejectNodeKey('');
    setRejectStrategy(view?.currentTask?.rejectStrategies?.[0] ?? 'TO_START');
  }, [view?.instance.instanceId, view?.currentTask?.taskId]);

  const finishAction = (msg: string, tone: 'success' | 'warning' = 'success', closeAfter = true) => {
    toast({ message: msg, state: tone });
    void queryClient.invalidateQueries({ queryKey: ['workflow'] });
    void queryClient.invalidateQueries({ queryKey: ['stage0', 'approval-tasks'] });
    void queryClient.invalidateQueries({ queryKey: ['stage0', 'workplace-overview'] });
    onActionSuccess?.();
    if (closeAfter) onClose();
  };

  const approveMutation = useMutation({
    mutationFn: () =>
      approveApprovalTask(view!.currentTask!.taskId, {
        comment: comment.trim() || '同意',
        formData: (view?.formView.editableFields?.length ?? 0) > 0 ? editableDraft : undefined,
      }),
    onSuccess: () => finishAction('已同意并流转至下一节点'),
    onError: (err) => toast({ message: err instanceof Error ? err.message : '审批通过失败', state: 'error' }),
  });

  const rejectMutation = useMutation({
    mutationFn: () =>
      rejectApprovalTask(view!.currentTask!.taskId, {
        comment: comment.trim() || '不同意，请补充材料后重新提交',
        targetNodeKey: rejectNodeKey || undefined,
        rejectStrategy: rejectStrategy || undefined,
      }),
    onSuccess: () => {
      setRejectOpen(false);
      finishAction('已驳回该审批单', 'warning');
    },
    onError: (err) => toast({ message: err instanceof Error ? err.message : '驳回失败', state: 'error' }),
  });

  const transferMutation = useMutation({
    mutationFn: () => {
      const targetUserId = Number(transferUserId.trim());
      if (!Number.isFinite(targetUserId) || targetUserId <= 0) {
        throw new Error('请输入有效的目标审批人用户 ID');
      }
      return transferApprovalTask(view!.currentTask!.taskId, {
        targetUserId,
        comment: comment.trim() || '转交处理',
      });
    },
    onSuccess: () => {
      setTransferOpen(false);
      setTransferUserId('');
      finishAction('任务已成功转办');
    },
    onError: (err) => toast({ message: err instanceof Error ? err.message : '转办失败', state: 'error' }),
  });

  const consultMutation = useMutation({
    mutationFn: () => {
      const targetUserId = Number(consultUserId.trim());
      if (!Number.isFinite(targetUserId) || targetUserId <= 0) {
        throw new Error('请输入有效的征询人用户 ID');
      }
      return consultApprovalTask(view!.currentTask!.taskId, {
        targetUserId,
        comment: comment.trim() || '委派征询意见',
      });
    },
    onSuccess: () => {
      setConsultOpen(false);
      setConsultUserId('');
      finishAction('已发起委派征询，处理完成后自动返回');
    },
    onError: (err) => toast({ message: err instanceof Error ? err.message : '委派征询失败', state: 'error' }),
  });

  const addSignMutation = useMutation({
    mutationFn: () => {
      const ids = addSignUserIds
        .split(/[,，\s]+/)
        .map((v) => Number(v.trim()))
        .filter((n) => Number.isFinite(n) && n > 0);
      if (ids.length === 0) throw new Error('请输入至少一个加签审批人 ID');
      return addSignApprovalTask(view!.currentTask!.taskId, {
        signUserIds: ids,
        mode: addSignMode,
        comment: comment.trim() || '动态加签审批',
      });
    },
    onSuccess: () => {
      setAddSignOpen(false);
      setAddSignUserIds('');
      finishAction('加签已完成', 'success', false);
      void detailQuery.refetch();
    },
    onError: (err) => toast({ message: err instanceof Error ? err.message : '加签失败', state: 'error' }),
  });

  const removeSignMutation = useMutation({
    mutationFn: () => {
      const ids = removeSignUserIds
        .split(/[,，\s]+/)
        .map((v) => Number(v.trim()))
        .filter((n) => Number.isFinite(n) && n > 0);
      if (ids.length === 0) throw new Error('请输入要减签的审批人 ID');
      return removeSignApprovalTask(view!.currentTask!.taskId, {
        signUserIds: ids,
        comment: comment.trim() || '动态减签',
      });
    },
    onSuccess: () => {
      setRemoveSignOpen(false);
      setRemoveSignUserIds('');
      finishAction('减签已完成', 'success', false);
      void detailQuery.refetch();
    },
    onError: (err) => toast({ message: err instanceof Error ? err.message : '减签失败', state: 'error' }),
  });

  const urgeMutation = useMutation({
    mutationFn: () => urgeApprovalTask(view!.currentTask!.taskId, { comment: comment.trim() || '请尽快审批' }),
    onSuccess: () => finishAction('已向当前审批人发送催办提醒', 'success', false),
    onError: (err) => toast({ message: err instanceof Error ? err.message : '催办失败', state: 'error' }),
  });

  const withdrawMutation = useMutation({
    mutationFn: () => withdrawApprovalInstance(view!.instance.instanceId),
    onSuccess: () => finishAction('流程已撤回', 'warning'),
    onError: (err) => toast({ message: err instanceof Error ? err.message : '撤回失败', state: 'error' }),
  });

  const terminateMutation = useMutation({
    mutationFn: () => terminateApprovalInstance(view!.instance.instanceId, comment.trim() || '终止流程'),
    onSuccess: () => finishAction('流程实例已终止', 'warning'),
    onError: (err) => toast({ message: err instanceof Error ? err.message : '终止失败', state: 'error' }),
  });

  const pauseMutation = useMutation({
    mutationFn: () => pauseProcessInstance(view!.instance.instanceId),
    onSuccess: () => {
      finishAction('流程实例已挂起', 'warning', false);
      void detailQuery.refetch();
    },
    onError: (err) => toast({ message: err instanceof Error ? err.message : '挂起失败', state: 'error' }),
  });

  const resumeMutation = useMutation({
    mutationFn: () => resumeProcessInstance(view!.instance.instanceId),
    onSuccess: () => {
      finishAction('流程实例已恢复运行', 'success', false);
      void detailQuery.refetch();
    },
    onError: (err) => toast({ message: err instanceof Error ? err.message : '恢复失败', state: 'error' }),
  });

  const waterfallSpans = React.useMemo<TraceWaterfallSpan[]>(() => {
    if (!view) return [];
    const spans: TraceWaterfallSpan[] = (view.traceView.histories ?? []).map((h) => ({
      id: h.historyId,
      nodeName: h.nodeName || h.nodeKey || '审批节点',
      operatorName: h.onBehalfOfUserName
        ? `${h.operatorName || '-'}（代 ${h.onBehalfOfUserName}）`
        : h.operatorName || '-',
      action: h.action || 'APPROVE',
      actionLabel: actionLabel(h.action),
      comment: h.comment,
      status: (h.action || '').toUpperCase() === 'REJECT' ? 'rejected' : 'completed',
      timestamp: h.createTime?.slice(5, 16),
      durationSeconds: h.durationSeconds,
    }));
    for (const active of view.traceView.activeNodes ?? []) {
      spans.push({
        id: `active-${active.taskId}`,
        nodeName: active.nodeName || active.nodeKey || '待审批节点',
        operatorName: active.assigneeName || '待指派',
        action: 'TODO',
        actionLabel: active.isTimeout === 1 ? '已超时待办' : '审批中',
        status: 'active',
        timestamp: active.createTime?.slice(5, 16),
      });
    }
    return spans;
  }, [view]);

  const flowchartGraph = React.useMemo(
    () => flowchartToGraph(view?.traceView?.flowchart),
    [view?.traceView?.flowchart],
  );

  const actions = view?.currentTask?.allowedActions;
  const canOperateTask =
    !readOnly &&
    Boolean(
      view?.currentTask &&
        actions &&
        (actions.canApprove ||
          actions.canReject ||
          actions.canTransfer ||
          actions.canConsult ||
          actions.canAddSign ||
          actions.canRemoveSign),
    );
  const canInstanceAction =
    (!readOnly && Boolean(actions?.canWithdraw || actions?.canUrge || actions?.canTerminate)) ||
    adminIntervene;

  const busyAction =
    approveMutation.isPending ||
    rejectMutation.isPending ||
    transferMutation.isPending ||
    consultMutation.isPending ||
    addSignMutation.isPending ||
    removeSignMutation.isPending ||
    urgeMutation.isPending ||
    withdrawMutation.isPending ||
    terminateMutation.isPending ||
    pauseMutation.isPending ||
    resumeMutation.isPending;

  const countersign = view?.currentTask?.countersignProgress;

  return (
    <Sheet open={open} onOpenChange={(nextOpen) => !nextOpen && onClose()}>
      <SheetContent side="right" size="xl" className="p-0">
        {detailQuery.isLoading ? (
          <div className="space-y-4 p-5">
            <Skeleton className="h-7 w-72" />
            <div className="grid grid-cols-12 gap-4">
              <Skeleton className="col-span-7 h-80" />
              <Skeleton className="col-span-5 h-80" />
            </div>
          </div>
        ) : view ? (
          <>
            <SheetHeader>
              <div className="flex flex-wrap items-center gap-2">
                <SheetTitle className="text-[16px]">{view.instance.title}</SheetTitle>
                <Badge tone={statusMeta(view.instance.status).tone} dot>
                  {statusMeta(view.instance.status).label}
                </Badge>
                <Badge tone={priorityMeta(view.instance.priority).tone}>
                  {priorityMeta(view.instance.priority).label}
                </Badge>
                {view.currentTask?.taskKind && view.currentTask.taskKind !== 'NORMAL' ? (
                  <Badge tone="info">{view.currentTask.taskKind}</Badge>
                ) : null}
              </div>
              <SheetDescription className="flex flex-wrap items-center gap-x-3 gap-y-1 text-xs">
                <span>单号：{view.instance.processNo || view.instance.instanceId}</span>
                <span>流程：{view.instance.processName || view.instance.processDefKey}</span>
                <span>发起人：{view.instance.startUserName || '-'}</span>
                <span className="inline-flex items-center gap-1 tabular-nums">
                  <IconClock className="size-3.5" stroke={1.75} />
                  已耗时 {formatElapsed(view.instance.elapsedSeconds)}
                </span>
              </SheetDescription>
            </SheetHeader>

            <div className="grid min-h-0 flex-1 grid-cols-1 divide-y divide-border overflow-hidden lg:grid-cols-12 lg:divide-x lg:divide-y-0">
              {/* 左栏：业务摘要卡 + 权限裁剪表单 + 会签进度 + 附件 */}
              <div className="space-y-4 overflow-y-auto bg-[#F8FAFC]/60 p-5 lg:col-span-7">
                {view.businessCard ? (
                  <div className="rounded-[8px] border border-border bg-card p-3.5">
                    <div className="mb-2.5 flex items-center justify-between gap-2">
                      <div className="flex items-center gap-1.5 text-[13px] font-semibold text-foreground">
                        <IconFileDescription className="size-4 text-primary" stroke={1.75} />
                        <span>{view.businessCard.summaryTitle || '业务单据摘要'}</span>
                      </div>
                      {view.businessCard.routePath ? (
                        <Button
                          variant="ghost"
                          size="xs"
                          onClick={() => {
                            onClose();
                            navigate(view.businessCard!.routePath!);
                          }}
                        >
                          <span>查看原单据</span>
                          <IconExternalLink className="size-3" stroke={1.75} />
                        </Button>
                      ) : null}
                    </div>
                    <div className="grid grid-cols-2 gap-2 text-xs">
                      {(view.businessCard.fields ?? []).map((f) => (
                        <div key={f.label} className="rounded-[6px] bg-slate-50/90 px-2.5 py-1.5">
                          <div className="text-[11px] text-muted-foreground">{f.label}</div>
                          <div className="mt-0.5 truncate font-medium text-foreground">{f.value}</div>
                        </div>
                      ))}
                    </div>
                  </div>
                ) : null}

                {countersign ? (
                  <div className="rounded-[8px] border border-border bg-card p-3.5 text-xs">
                    <div className="mb-2 flex items-center justify-between">
                      <span className="font-semibold text-foreground">
                        会签进度（{countersign.signType || 'ALL'}）
                      </span>
                      <Badge tone="info">
                        已表决 {countersign.votedCount ?? 0} / {countersign.totalCount ?? 0}（同意{' '}
                        {countersign.approveCount ?? 0}）
                      </Badge>
                    </div>
                    <div className="h-2 w-full overflow-hidden rounded-full bg-slate-100">
                      <div
                        className="h-full bg-primary transition-all"
                        style={{
                          width: `${Math.min(
                            100,
                            Math.round(
                              ((countersign.votedCount ?? 0) / Math.max(1, countersign.totalCount ?? 1)) * 100,
                            ),
                          )}%`,
                        }}
                      />
                    </div>
                    {(countersign.votes ?? []).length > 0 ? (
                      <div className="mt-2.5 flex flex-wrap gap-1.5">
                        {(countersign.votes ?? []).map((v, idx) => (
                          <Badge
                            key={idx}
                            tone={v.voteResult === 'APPROVE' ? 'success' : v.voteResult === 'REJECT' ? 'danger' : 'neutral'}
                          >
                            {v.voterName || v.voterId}：{v.voteResult}
                          </Badge>
                        ))}
                      </div>
                    ) : null}
                  </div>
                ) : null}

                <div className="rounded-[8px] border border-border bg-card p-4">
                  <div className="mb-3 flex items-center justify-between">
                    <span className="text-[13px] font-semibold text-foreground">
                      {view.formView.formName || '审批表单内容'}
                    </span>
                    {view.formView.formVersion ? (
                      <Badge tone="neutral">v{view.formView.formVersion}</Badge>
                    ) : null}
                  </div>
                  <FormSchemaRenderer
                    fields={view.formView.fields}
                    value={editableDraft}
                    onChange={setEditableDraft}
                    readOnly={!canOperateTask}
                    editableFields={view.formView.editableFields}
                    requiredFields={view.formView.requiredFields}
                    uploadContext={{ taskId: view.currentTask?.taskId }}
                  />
                </div>

                {(view.formView.attachments ?? []).length > 0 ? (
                  <div className="rounded-[8px] border border-border bg-card p-3.5">
                    <div className="mb-2 flex items-center gap-1.5 text-xs font-semibold text-foreground">
                      <IconPaperclip className="size-4 text-primary" stroke={1.75} />
                      <span>关联附件（{view.formView.attachments?.length}）</span>
                    </div>
                    <div className="space-y-1.5">
                      {(view.formView.attachments ?? []).map((att) => (
                        <div
                          key={att.attachmentId}
                          className="flex items-center justify-between gap-2 rounded-[6px] border border-border/70 px-2.5 py-1.5 text-xs"
                        >
                          <span className="truncate font-medium text-foreground">{att.fileName}</span>
                          <span className="shrink-0 text-[11px] text-slate-400">
                            {att.uploaderName || '-'} · {att.uploadTime?.slice(0, 10) || '-'}
                          </span>
                        </div>
                      ))}
                    </div>
                  </div>
                ) : null}
              </div>

              {/* 右栏：流转轨迹 & 运行态流程图 */}
              <div className="flex min-h-0 flex-col overflow-hidden bg-card p-4 lg:col-span-5">
                <Tabs defaultValue="trace" className="flex min-h-0 flex-1 flex-col">
                  <TabsList className="mb-3">
                    <TabsTrigger value="trace">流转轨迹（{waterfallSpans.length}）</TabsTrigger>
                    <TabsTrigger value="graph">流程图高亮</TabsTrigger>
                  </TabsList>
                  <TabsContent value="trace" className="min-h-0 flex-1 overflow-y-auto pr-1">
                    <TraceWaterfall spans={waterfallSpans} />
                  </TabsContent>
                  <TabsContent value="graph" className="min-h-0 flex-1 overflow-hidden">
                    {flowchartGraph ? (
                      <ProcessGraphCanvas model={flowchartGraph} readOnly className="h-full" />
                    ) : (
                      <div className="flex h-48 items-center justify-center rounded-[8px] border border-dashed border-border text-xs text-muted-foreground">
                        暂无可视化流程图数据
                      </div>
                    )}
                  </TabsContent>
                </Tabs>
              </div>
            </div>

            {/* 底部吸底操作栏 */}
            {canOperateTask || canInstanceAction ? (
              <SheetFooter className="flex-wrap gap-2 bg-card">
                <div className="min-w-[180px] flex-1">
                  <Input
                    value={comment}
                    onChange={(e) => setComment(e.target.value)}
                    placeholder="填写审批或干预意见（选填）…"
                  />
                </div>
                <div className="flex shrink-0 flex-wrap items-center gap-1.5">
                  {actions?.canUrge && view.currentTask ? (
                    <Button
                      variant="outline"
                      size="default"
                      disabled={busyAction}
                      onClick={() => urgeMutation.mutate()}
                    >
                      <IconBellRinging className="size-3.5" stroke={1.75} />
                      <span>催办</span>
                    </Button>
                  ) : null}

                  {actions?.canWithdraw ? (
                    <Button
                      variant="outline"
                      size="default"
                      disabled={busyAction}
                      onClick={() => withdrawMutation.mutate()}
                    >
                      <IconArrowBackUp className="size-3.5" stroke={1.75} />
                      <span>撤回</span>
                    </Button>
                  ) : null}

                  {adminIntervene && view.instance.status === 'RUNNING' ? (
                    <Button
                      variant="outline"
                      size="default"
                      disabled={busyAction}
                      onClick={() => pauseMutation.mutate()}
                    >
                      <IconPlayerPause className="size-3.5" stroke={1.75} />
                      <span>挂起</span>
                    </Button>
                  ) : null}

                  {adminIntervene &&
                  (view.instance.status === 'SUSPENDED' || view.instance.status === 'PAUSED') ? (
                    <Button
                      variant="outline"
                      size="default"
                      disabled={busyAction}
                      onClick={() => resumeMutation.mutate()}
                    >
                      <IconPlayerPlay className="size-3.5" stroke={1.75} />
                      <span>恢复</span>
                    </Button>
                  ) : null}

                  {(actions?.canTerminate || adminIntervene) &&
                  view.instance.status !== 'COMPLETED' &&
                  view.instance.status !== 'TERMINATED' ? (
                    <Button
                      variant="outline"
                      size="default"
                      disabled={busyAction}
                      onClick={() => terminateMutation.mutate()}
                      className="text-rose-600 hover:text-rose-700"
                    >
                      <IconPlayerStop className="size-3.5" stroke={1.75} />
                      <span>终止</span>
                    </Button>
                  ) : null}

                  {canOperateTask && actions?.canAddSign ? (
                    <Popover open={addSignOpen} onOpenChange={setAddSignOpen}>
                      <PopoverTrigger
                        render={<Button variant="outline" size="default" disabled={busyAction} />}
                      >
                        <IconUserPlus className="size-3.5" stroke={1.75} />
                        <span>加签</span>
                      </PopoverTrigger>
                      <PopoverContent align="end" className="w-72 space-y-2.5">
                        <div className="text-xs font-semibold text-foreground">动态加签审批人</div>
                        <Select
                          value={addSignMode}
                          onValueChange={(v) => {
                            if (v) setAddSignMode(v as 'BEFORE' | 'AFTER' | 'PARALLEL');
                          }}
                        >
                          <SelectTrigger className="w-full text-xs">
                            <SelectValue />
                          </SelectTrigger>
                          <SelectContent>
                            <SelectItem value="BEFORE">前加签（先由加签人审批）</SelectItem>
                            <SelectItem value="PARALLEL">并加签（当前节点并行审批）</SelectItem>
                            <SelectItem value="AFTER">后加签（本人通过后流转）</SelectItem>
                          </SelectContent>
                        </Select>
                        <UnifiedOrgPicker
                          mode="user"
                          multiple
                          value={addSignUserIds
                            .split(/[,，\s]+/)
                            .map((s) => Number(s.trim()))
                            .filter((n) => Number.isFinite(n) && n > 0)}
                          onChange={(val) =>
                            setAddSignUserIds(Array.isArray(val) ? val.join(',') : val ? String(val) : '')
                          }
                          placeholder="选择加签人员"
                        />
                        <Button
                          size="sm"
                          className="w-full"
                          disabled={addSignMutation.isPending}
                          onClick={() => addSignMutation.mutate()}
                        >
                          确认加签
                        </Button>
                      </PopoverContent>
                    </Popover>
                  ) : null}

                  {canOperateTask && actions?.canRemoveSign ? (
                    <Popover open={removeSignOpen} onOpenChange={setRemoveSignOpen}>
                      <PopoverTrigger
                        render={<Button variant="outline" size="default" disabled={busyAction} />}
                      >
                        <IconUserMinus className="size-3.5" stroke={1.75} />
                        <span>减签</span>
                      </PopoverTrigger>
                      <PopoverContent align="end" className="w-64 space-y-2.5">
                        <div className="text-xs font-semibold text-foreground">移出加签/会签人</div>
                        <UnifiedOrgPicker
                          mode="user"
                          multiple
                          value={removeSignUserIds
                            .split(/[,，\s]+/)
                            .map((s) => Number(s.trim()))
                            .filter((n) => Number.isFinite(n) && n > 0)}
                          onChange={(val) =>
                            setRemoveSignUserIds(Array.isArray(val) ? val.join(',') : val ? String(val) : '')
                          }
                          placeholder="选择需移出的会签/加签人"
                        />
                        <Button
                          size="sm"
                          variant="outline"
                          className="w-full"
                          disabled={removeSignMutation.isPending}
                          onClick={() => removeSignMutation.mutate()}
                        >
                          确认减签
                        </Button>
                      </PopoverContent>
                    </Popover>
                  ) : null}

                  {canOperateTask && actions?.canConsult ? (
                    <Popover open={consultOpen} onOpenChange={setConsultOpen}>
                      <PopoverTrigger
                        render={<Button variant="outline" size="default" disabled={busyAction} />}
                      >
                        <IconMessageForward className="size-3.5" stroke={1.75} />
                        <span>征询</span>
                      </PopoverTrigger>
                      <PopoverContent align="end" className="w-64 space-y-2.5">
                        <div className="text-xs font-semibold text-foreground">委派征询（审完归还）</div>
                        <UnifiedOrgPicker
                          mode="user"
                          value={consultUserId ? Number(consultUserId) : undefined}
                          onChange={(val) =>
                            setConsultUserId(typeof val === 'number' ? String(val) : '')
                          }
                          placeholder="选择征询同事"
                        />
                        <Button
                          size="sm"
                          className="w-full"
                          disabled={consultMutation.isPending}
                          onClick={() => consultMutation.mutate()}
                        >
                          确认征询
                        </Button>
                      </PopoverContent>
                    </Popover>
                  ) : null}

                  {canOperateTask && actions?.canTransfer ? (
                    <Popover open={transferOpen} onOpenChange={setTransferOpen}>
                      <PopoverTrigger
                        render={<Button variant="outline" size="default" disabled={busyAction} />}
                      >
                        <IconUserShare className="size-3.5" stroke={1.75} />
                        <span>转办</span>
                      </PopoverTrigger>
                      <PopoverContent align="end" className="w-64 space-y-2.5">
                        <div className="text-xs font-semibold text-foreground">转办给他人审批</div>
                        <UnifiedOrgPicker
                          mode="user"
                          value={transferUserId ? Number(transferUserId) : undefined}
                          onChange={(val) =>
                            setTransferUserId(typeof val === 'number' ? String(val) : '')
                          }
                          placeholder="选择目标审批人"
                        />
                        <Button
                          size="sm"
                          className="w-full"
                          disabled={transferMutation.isPending}
                          onClick={() => transferMutation.mutate()}
                        >
                          确认转办
                        </Button>
                      </PopoverContent>
                    </Popover>
                  ) : null}

                  {canOperateTask && actions?.canReject ? (
                    <Popover open={rejectOpen} onOpenChange={setRejectOpen}>
                      <PopoverTrigger
                        render={
                          <Button
                            variant="outline"
                            size="default"
                            disabled={busyAction}
                            className="border-rose-200 text-rose-600 hover:bg-rose-50 hover:text-rose-700"
                          />
                        }
                      >
                        <IconArrowBackUp className="size-3.5" stroke={1.75} />
                        <span>驳回</span>
                      </PopoverTrigger>
                      <PopoverContent align="end" className="w-72 space-y-2.5">
                        <div className="text-xs font-semibold text-foreground">选择驳回策略与目标节点</div>
                        {(view.currentTask?.rejectStrategies ?? []).length > 0 ? (
                          <Select
                            value={rejectStrategy}
                            onValueChange={(v) => {
                              if (v !== null) setRejectStrategy(v);
                            }}
                          >
                            <SelectTrigger className="w-full text-xs">
                              <SelectValue placeholder="选择退回方式" />
                            </SelectTrigger>
                            <SelectContent>
                              {(view.currentTask?.rejectStrategies ?? []).map((st) => (
                                <SelectItem key={st} value={st}>
                                  {labelOf(st, WORKFLOW_REJECT_STRATEGY_LABELS)}
                                </SelectItem>
                              ))}
                            </SelectContent>
                          </Select>
                        ) : null}
                        {(view.currentTask?.rejectableNodes ?? []).length > 0 ? (
                          <Select
                            value={rejectNodeKey || '__DEFAULT__'}
                            onValueChange={(v) =>
                              setRejectNodeKey(!v || v === '__DEFAULT__' ? '' : v)
                            }
                          >
                            <SelectTrigger className="w-full text-xs">
                              <SelectValue placeholder="默认退回策略目标" />
                            </SelectTrigger>
                            <SelectContent>
                              <SelectItem value="__DEFAULT__">默认退回策略目标</SelectItem>
                              {(view.currentTask?.rejectableNodes ?? []).map((n) => (
                                <SelectItem key={n.nodeKey} value={n.nodeKey}>
                                  {n.nodeName || n.nodeKey}
                                </SelectItem>
                              ))}
                            </SelectContent>
                          </Select>
                        ) : null}
                        <Button
                          size="sm"
                          variant="destructive"
                          className="w-full"
                          disabled={rejectMutation.isPending}
                          onClick={() => rejectMutation.mutate()}
                        >
                          确认驳回
                        </Button>
                      </PopoverContent>
                    </Popover>
                  ) : null}

                  {canOperateTask && actions?.canApprove ? (
                    <Button
                      size="default"
                      disabled={busyAction}
                      onClick={() => approveMutation.mutate()}
                    >
                      <IconCheck className="size-3.5" stroke={2} />
                      <span>同意</span>
                    </Button>
                  ) : null}
                </div>
              </SheetFooter>
            ) : null}
          </>
        ) : (
          <div className="p-6 text-center text-xs text-muted-foreground">
            未找到对应的流程实例或无查看权限
          </div>
        )}
      </SheetContent>
    </Sheet>
  );
}
