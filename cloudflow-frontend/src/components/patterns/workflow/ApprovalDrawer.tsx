import * as React from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useNavigate } from 'react-router-dom';
import {
  IconArrowRight,
  IconExternalLink,
  IconLink,
  IconLock,
  IconPrinter,
  IconUsers,
} from '@tabler/icons-react';
import {
  Sheet,
  SheetContent,
  SheetDescription,
  SheetHeader,
  SheetTitle,
} from '@/components/ui/sheet';
import { Badge } from '@/components/ui/badge';
import { Button } from '@/components/ui/button';
import { Progress } from '@/components/ui/progress';
import { Tabs, TabsContent, TabsList, TabsTrigger } from '@/components/ui/tabs';
import { Skeleton } from '@/components/ui/skeleton';
import { AgentTrail, type AgentTrailState, type AgentTrailStep } from '@/components/ui/agent-trail';
import { HandoffSwimlanes, type SwimlaneLane, type SwimlaneTask, type SwimlaneTaskStatus } from '@/components/ui/handoff-swimlanes';
import { TraceWaterfall, type TraceWaterfallSpan } from '@/components/ui/trace-waterfall';
import { AttachmentList, type AttachmentItem } from '@/components/ui/attachment';
import { CommentThreadClean } from '@/components/ui/comment-thread-clean';
import { PrintPreviewModal } from '@/components/patterns/print-preview/PrintPreviewModal';
import { toast } from '@/components/ui/toast';
import {
  addInstanceComment,
  getApprovalWorkspace,
  getApprovalWorkspaceByTask,
  getFormFileDownloadUrl,
} from '@/services/workflow';
import type { TrailStepVO, WorkflowNodeDef } from '@/services/workflow/types';
import { cn } from '@/lib/utils';
import { FormSchemaRenderer, validateFormValues } from './FormSchemaRenderer';
import { ApprovalActionBar } from './ApprovalActionBar';
import { formatDurationMs, getInstanceStatusMeta, getPriorityMeta } from './workflowFormatters';

export interface ApprovalDrawerProps {
  open: boolean;
  onOpenChange: (open: boolean) => void;
  instanceId?: string | null;
  taskId?: string | null;
  onActionCompleted?: () => void;
}

function mapTrailState(step: TrailStepVO): AgentTrailState {
  const s = (step.status ?? step.actionType ?? '').toUpperCase();
  if (['REJECT', 'REJECT_JUMP', 'TERMINATE', 'AUTO_REJECT'].includes(s)) return 'failed';
  if (['WITHDRAW', 'CANCEL', 'INVALIDATE'].includes(s)) return 'declined';
  if (['PENDING', 'WAITING', 'RUNNING'].includes(s)) return 'waiting';
  if (s === 'SKIP') return 'skipped';
  return 'done';
}

function mapSwimlaneStatus(status: string): SwimlaneTaskStatus {
  const s = status.toUpperCase();
  if (['DONE', 'COMPLETED', 'PASSED', 'APPROVED'].includes(s)) return 'done';
  if (['ACTIVE', 'RUNNING'].includes(s)) return 'active';
  if (['WAITING', 'PENDING'].includes(s)) return 'waiting';
  if (['REJECTED', 'FAILED', 'TERMINATED'].includes(s)) return 'failed';
  if (s === 'SKIPPED') return 'skipped';
  return 'queued';
}

export function ApprovalDrawer({
  open,
  onOpenChange,
  instanceId,
  taskId,
  onActionCompleted,
}: ApprovalDrawerProps) {
  const navigate = useNavigate();
  const queryClient = useQueryClient();
  const [activeInstanceId, setActiveInstanceId] = React.useState<string | null>(instanceId ?? null);
  const [activeTaskId, setActiveTaskId] = React.useState<string | null>(taskId ?? null);
  const [formData, setFormData] = React.useState<Record<string, unknown>>({});
  const [fieldErrors, setFieldErrors] = React.useState<Record<string, string>>({});
  const [crossErrors, setCrossErrors] = React.useState<string[]>([]);
  const [printOpen, setPrintOpen] = React.useState(false);

  React.useEffect(() => {
    setActiveInstanceId(instanceId ?? null);
    setActiveTaskId(taskId ?? null);
  }, [instanceId, taskId, open]);

  const wsQuery = useQuery({
    queryKey: ['workflow', 'workspace', activeInstanceId, activeTaskId],
    queryFn: () =>
      activeInstanceId
        ? getApprovalWorkspace(activeInstanceId, activeTaskId)
        : getApprovalWorkspaceByTask(activeTaskId!),
    enabled: open && Boolean(activeInstanceId || activeTaskId),
  });

  React.useEffect(() => {
    if (wsQuery.data) {
      setFormData(wsQuery.data.formData ?? {});
      setFieldErrors({});
      setCrossErrors([]);
    }
  }, [wsQuery.data]);

  const commentMutation = useMutation({
    mutationFn: (content: string) => addInstanceComment(wsQuery.data!.instance.instanceId, content),
    onSuccess: () => {
      toast.success('评论已发布');
      void wsQuery.refetch();
    },
  });

  const ws = wsQuery.data;
  const statusMeta = getInstanceStatusMeta(ws?.instance.status);
  const priorityMeta = getPriorityMeta(ws?.instance.priority);
  const slaPct = ws?.currentTask?.slaPercentUsed ?? 0;
  const slaTone =
    ws?.currentTask?.isTimeout === 1 || slaPct >= 100
      ? 'danger'
      : slaPct >= 75
        ? 'warning'
        : 'success';

  const hasEditableField = React.useMemo(
    () => Object.values(ws?.fieldPermissions ?? {}).some((p) => p.editable),
    [ws?.fieldPermissions],
  );

  const handleValidateForm = React.useCallback(() => {
    if (!ws || !hasEditableField) return true;
    const res = validateFormValues(ws.formSchema, formData, ws.fieldPermissions);
    setFieldErrors(res.fieldErrors);
    setCrossErrors(res.crossErrors);
    if (!res.valid) {
      toast.warning('请先补全当前节点必填的办理或表单字段');
      return false;
    }
    return true;
  }, [formData, hasEditableField, ws]);

  const trailSteps: AgentTrailStep[] = React.useMemo(
    () =>
      (ws?.trail ?? []).map((t) => ({
        id: t.actionId,
        title: t.nodeName || t.actionLabel || '审批节点',
        tag: t.actionLabel || t.actionType,
        state: mapTrailState(t),
        actorName: t.operatorName,
        actorDept: t.operatorDeptName,
        onBehalfOf: t.onBehalfOfUserName,
        timestamp: t.createTime?.slice(5, 16),
        durationText: t.durationMs ? formatDurationMs(t.durationMs) : undefined,
        comment: t.comment,
        signatureUrl: t.signatureFileId ? getFormFileDownloadUrl(t.signatureFileId) : undefined,
        verifiedLabel: t.verifiedMode && t.verifiedMode !== 'NONE' ? `核验: ${t.verifiedMode}` : undefined,
      })),
    [ws?.trail],
  );

  const swimlaneData = React.useMemo(() => {
    const laneMap = new Map<string, SwimlaneLane>();
    const tasks: SwimlaneTask[] = [];
    const sorted = [...(ws?.swimlanes ?? [])].sort((a, b) => a.order - b.order);
    let prevId: string | null = null;
    for (const item of sorted) {
      const laneId = item.laneId || item.assigneeName || 'system';
      if (!laneMap.has(laneId)) {
        laneMap.set(laneId, {
          id: laneId,
          name: item.laneName || item.assigneeName || '系统流转',
          kind: item.nodeType === 'APPROVAL' || item.nodeType === 'HANDLING' ? 'person' : 'agent',
        });
      }
      const id = `${item.nodeKey}_${item.order}`;
      tasks.push({
        id,
        lane: laneId,
        title: item.nodeName,
        kind: item.nodeType === 'START' ? 'start' : item.nodeType === 'END' ? 'end' : 'task',
        status: mapSwimlaneStatus(item.status),
        after: prevId ? [prevId] : undefined,
        duration: item.durationMs ? formatDurationMs(item.durationMs) : undefined,
      });
      prevId = id;
    }
    return { lanes: Array.from(laneMap.values()), tasks };
  }, [ws?.swimlanes]);

  const waterfallSpans: TraceWaterfallSpan[] = React.useMemo(
    () =>
      (ws?.waterfall ?? []).map((w, idx) => ({
        id: `${w.nodeKey}_${idx}`,
        nodeName: w.nodeName,
        operatorName: w.executorName || '系统',
        action: w.status,
        actionLabel: w.nodeType || w.status,
        status:
          w.status === 'REJECTED'
            ? 'rejected'
            : w.status === 'RUNNING' || w.status === 'ACTIVE'
              ? 'active'
              : w.status === 'PENDING'
                ? 'pending'
                : 'completed',
        timestamp: w.startTime?.slice(5, 16),
        durationSeconds: w.totalMs ? Math.round(w.totalMs / 1000) : 0,
      })),
    [ws?.waterfall],
  );

  const attachmentItems: AttachmentItem[] = React.useMemo(
    () =>
      (ws?.attachments ?? []).map((a) => ({
        id: a.fileId,
        fileName: a.fileName,
        size: a.size,
        extension: a.extension,
        fieldLabel: a.fieldLabel,
        previewUrl: a.downloadUrl || getFormFileDownloadUrl(a.fileId),
        downloadUrl: a.downloadUrl || getFormFileDownloadUrl(a.fileId),
      })),
    [ws?.attachments],
  );

  return (
    <>
      <Sheet open={open} onOpenChange={onOpenChange}>
        <SheetContent side="right" className="flex w-full max-w-none flex-col gap-0 p-0 sm:max-w-[920px]">
          <SheetHeader className="border-b border-border px-4 py-3 sm:px-6 sm:py-4">
            <div className="flex flex-wrap items-start justify-between gap-3 pr-8">
              <div className="min-w-0 flex-1">
                <div className="flex flex-wrap items-center gap-2">
                  <SheetTitle className="truncate text-base">{ws?.instance.title ?? '审批单详情'}</SheetTitle>
                  <Badge tone="neutral" className={cn('h-5 px-1.5 text-[11px]', statusMeta.className)}>
                    {statusMeta.label}
                  </Badge>
                  <Badge tone="neutral" className={cn('h-5 px-1.5 text-[11px]', priorityMeta.className)}>
                    {priorityMeta.label}
                  </Badge>
                  {ws?.instance.starterLeft === 1 ? (
                    <Badge tone="neutral" className="h-5 bg-amber-500/15 px-1.5 text-[11px] text-amber-700">
                      发起人已离职
                    </Badge>
                  ) : null}
                </div>
                <SheetDescription className="mt-1 flex flex-wrap items-center gap-x-3 gap-y-1 text-xs">
                  <span className="font-mono">{ws?.instance.processNo || ws?.instance.instanceId}</span>
                  <span>{ws?.instance.processName}</span>
                  <span>发起人：{ws?.instance.startUserName}</span>
                  {ws?.instance.startTime ? <span className="font-mono">{ws.instance.startTime}</span> : null}
                </SheetDescription>
              </div>

              {ws ? (
                <div className="flex shrink-0 items-center gap-2">
                  <Button type="button" variant="outline" size="sm" onClick={() => setPrintOpen(true)}>
                    <IconPrinter className="mr-1.5 size-3.5" />
                    套打审批单
                  </Button>
                </div>
              ) : null}
            </div>

            {ws?.currentTask?.dueTime ? (
              <div className="mt-3 rounded-[9px] border border-border/70 bg-muted/25 px-3 py-2">
                <Progress
                  value={Math.min(100, slaPct)}
                  tone={slaTone}
                  size="xs"
                  label={`当前节点「${ws.currentTask.nodeName}」· 截止 ${ws.currentTask.dueTime.slice(5, 16)}${ws.currentTask.isTimeout === 1 ? '（已超时）' : ''}`}
                />
              </div>
            ) : null}
          </SheetHeader>

          {wsQuery.isLoading ? (
            <div className="flex-1 space-y-4 p-6">
              <Skeleton className="h-24 w-full" />
              <Skeleton className="h-44 w-full" />
              <Skeleton className="h-44 w-full" />
            </div>
          ) : ws ? (
            <div className="flex-1 space-y-5 overflow-y-auto px-6 py-5">
              {/* 业务单据源摘要卡 */}
              {ws.businessCard ? (
                <div className="rounded-[12px] border border-border bg-muted/20 p-4">
                  <div className="mb-2.5 flex flex-wrap items-center justify-between gap-2">
                    <div className="flex items-center gap-2 text-xs font-semibold text-foreground">
                      <Badge tone="neutral" className="h-5 px-1.5 text-[10px]">
                        {ws.businessCard.businessTypeLabel || ws.businessCard.businessType}
                      </Badge>
                      {ws.businessCard.businessNo ? (
                        <span className="font-mono text-muted-foreground">{ws.businessCard.businessNo}</span>
                      ) : null}
                    </div>
                    {ws.businessCard.detailRoute ? (
                      <Button
                        type="button"
                        variant="ghost"
                        size="sm"
                        className="h-7 px-2 text-xs text-primary"
                        onClick={() => {
                          onOpenChange(false);
                          navigate(ws.businessCard!.detailRoute!);
                        }}
                      >
                        <IconExternalLink className="mr-1 size-3.5" />
                        跳转源业务单据
                      </Button>
                    ) : null}
                  </div>
                  <div className="grid gap-2.5 sm:grid-cols-3">
                    {ws.businessCard.fields.map((f) => (
                      <div key={f.key} className="rounded-[8px] border border-border/70 bg-card px-3 py-2">
                        <div className="text-[11px] text-muted-foreground">{f.label}</div>
                        <div className="mt-0.5 truncate text-xs font-medium text-foreground">{f.value || '-'}</div>
                      </div>
                    ))}
                  </div>
                </div>
              ) : null}

              {/* 关联审批单 */}
              {ws.linkedInstances.length > 0 ? (
                <div className="space-y-2">
                  <div className="text-xs font-semibold text-foreground">关联审批单</div>
                  <div className="grid gap-2 sm:grid-cols-2">
                    {ws.linkedInstances.map((link) => {
                      const lm = getInstanceStatusMeta(link.status);
                      return (
                        <button
                          key={`${link.direction}_${link.instanceId}`}
                          type="button"
                          onClick={() => {
                            setActiveInstanceId(link.instanceId);
                            setActiveTaskId(null);
                          }}
                          className="flex items-center justify-between gap-2 rounded-[10px] border border-border bg-card px-3 py-2 text-left transition-colors hover:border-primary/40 hover:bg-muted/25"
                        >
                          <div className="min-w-0">
                            <div className="flex items-center gap-1.5 text-xs font-medium text-foreground">
                              <IconLink className="size-3.5 shrink-0 text-primary" />
                              <span className="truncate">{link.title}</span>
                            </div>
                            <div className="mt-0.5 flex items-center gap-1.5 text-[11px] text-muted-foreground">
                              <span className="font-mono">{link.processNo}</span>
                              {link.exclusiveLocked ? (
                                <span className="inline-flex items-center gap-0.5 text-amber-600">
                                  <IconLock className="size-2.5" /> 独占关联
                                </span>
                              ) : null}
                            </div>
                          </div>
                          <Badge tone="neutral" className={cn('h-5 shrink-0 px-1.5 text-[10px]', lm.className)}>
                            {lm.label}
                          </Badge>
                        </button>
                      );
                    })}
                  </div>
                </div>
              ) : null}

              {/* 会签/票签实时进度 */}
              {ws.countersign ? (
                <div className="rounded-[12px] border border-border bg-card p-4">
                  <div className="mb-2 flex items-center justify-between text-xs">
                    <span className="flex items-center gap-1.5 font-semibold text-foreground">
                      <IconUsers className="size-4 text-primary" />
                      会签进度（{ws.countersign.signMode}）
                    </span>
                    <span className="font-mono text-muted-foreground">
                      已表决 {ws.countersign.votedCount}/{ws.countersign.totalCount} · 同意 {ws.countersign.approveCount}
                    </span>
                  </div>
                  <Progress
                    value={
                      ws.countersign.totalCount > 0
                        ? Math.round((ws.countersign.votedCount / ws.countersign.totalCount) * 100)
                        : 0
                    }
                    tone="info"
                    size="sm"
                  />
                  <div className="mt-2.5 flex flex-wrap gap-1.5">
                    {ws.countersign.votes.map((v) => (
                      <Badge key={v.voterId} tone="neutral" className="h-6 gap-1 text-xs font-normal">
                        <span>{v.voterName}</span>
                        <span
                          className={
                            v.voteResult === 'APPROVE'
                              ? 'text-emerald-600'
                              : v.voteResult === 'REJECT'
                                ? 'text-red-600'
                                : 'text-muted-foreground'
                          }
                        >
                          {v.voteResult === 'APPROVE' ? '同意' : v.voteResult === 'REJECT' ? '驳回' : '待表决'}
                        </span>
                      </Badge>
                    ))}
                  </div>
                </div>
              ) : null}

              {/* 低代码表单区（带节点字段权限与脱敏投影） */}
              {ws.formSchema && ws.formSchema.items.length > 0 ? (
                <div className="space-y-2.5">
                  <div className="text-xs font-semibold text-foreground">表单详情</div>
                  <FormSchemaRenderer
                    schema={ws.formSchema}
                    instanceId={ws.instance.instanceId}
                    definitionId={ws.instance.definitionId}
                    values={formData}
                    fieldPermissions={ws.fieldPermissions}
                    readOnly={!hasEditableField}
                    fieldErrors={fieldErrors}
                    crossErrors={crossErrors}
                    onChange={setFormData}
                    onOpenLinkedInstance={(linkedId) => {
                      setActiveInstanceId(linkedId);
                      setActiveTaskId(null);
                    }}
                  />
                </div>
              ) : null}

              {/* 统一附件与灯箱 */}
              {attachmentItems.length > 0 ? (
                <div className="space-y-2">
                  <div className="text-xs font-semibold text-foreground">相关附件（{attachmentItems.length}）</div>
                  <AttachmentList items={attachmentItems} readOnly />
                </div>
              ) : null}

              {/* 五视角流转轨迹 */}
              <Tabs defaultValue="trail" className="space-y-3">
                <TabsList variant="tray">
                  <TabsTrigger value="trail" className="text-xs">审批轨迹</TabsTrigger>
                  <TabsTrigger value="swimlanes" className="text-xs">协作泳道</TabsTrigger>
                  <TabsTrigger value="waterfall" className="text-xs">耗时瀑布</TabsTrigger>
                  <TabsTrigger value="graph" className="text-xs">流程图态</TabsTrigger>
                  <TabsTrigger value="comments" className="text-xs">
                    评论讨论 ({ws.comments.length})
                  </TabsTrigger>
                </TabsList>

                <TabsContent value="trail">
                  <AgentTrail steps={trailSteps} />
                </TabsContent>

                <TabsContent value="swimlanes">
                  {swimlaneData.tasks.length > 0 ? (
                    <HandoffSwimlanes lanes={swimlaneData.lanes} tasks={swimlaneData.tasks} title="审批协作泳道" />
                  ) : (
                    <div className="rounded-[10px] border border-border py-10 text-center text-xs text-muted-foreground">
                      暂无泳道流转数据
                    </div>
                  )}
                </TabsContent>

                <TabsContent value="waterfall">
                  <div className="rounded-[12px] border border-border bg-card p-4">
                    <TraceWaterfall spans={waterfallSpans} />
                  </div>
                </TabsContent>

                <TabsContent value="graph">
                  <ReadOnlyGraphStrip
                    nodes={ws.graph?.nodes ?? []}
                    completedKeys={ws.completedNodeKeys}
                    activeKeys={ws.activeNodeKeys}
                    rejectedKeys={ws.rejectedNodeKeys}
                  />
                </TabsContent>

                <TabsContent value="comments">
                  <CommentThreadClean
                    messages={ws.comments.map((c) => ({
                      id: c.actionId,
                      authorName: c.operatorName,
                      content: c.content,
                      createdAt: c.createTime?.slice(5, 16),
                    }))}
                    submitting={commentMutation.isPending}
                    onSubmit={async (content) => {
                      await commentMutation.mutateAsync(content);
                    }}
                  />
                </TabsContent>
              </Tabs>
            </div>
          ) : null}

          {ws ? (
            <ApprovalActionBar
              workspace={ws}
              formData={formData}
              onValidateForm={handleValidateForm}
              onSuccess={() => {
                void queryClient.invalidateQueries({ queryKey: ['workflow'] });
                void queryClient.invalidateQueries({ queryKey: ['stage0', 'workplace-overview'] });
                void wsQuery.refetch();
                onActionCompleted?.();
              }}
            />
          ) : null}
        </SheetContent>
      </Sheet>

      {ws ? (
        <PrintPreviewModal
          open={printOpen}
          onOpenChange={setPrintOpen}
          bizType="WORKFLOW_INSTANCE"
          bizId={ws.instance.instanceId}
          title={`套打审批单 · ${ws.instance.processNo || ws.instance.title}`}
        />
      ) : null}
    </>
  );
}

function ReadOnlyGraphStrip({
  nodes,
  completedKeys,
  activeKeys,
  rejectedKeys,
}: {
  nodes: WorkflowNodeDef[];
  completedKeys: string[];
  activeKeys: string[];
  rejectedKeys: string[];
}) {
  const doneSet = new Set(completedKeys);
  const activeSet = new Set(activeKeys);
  const rejSet = new Set(rejectedKeys);

  if (nodes.length === 0) {
    return (
      <div className="rounded-[10px] border border-border py-10 text-center text-xs text-muted-foreground">
        暂无流程图结构快照
      </div>
    );
  }

  return (
    <div className="rounded-[12px] border border-border bg-card p-4">
      <div className="mb-3 flex flex-wrap items-center gap-3 text-[11px] text-muted-foreground">
        <span className="inline-flex items-center gap-1"><span className="size-2 rounded-full bg-emerald-500" /> 已完成</span>
        <span className="inline-flex items-center gap-1"><span className="size-2 rounded-full bg-blue-500" /> 当前停留</span>
        <span className="inline-flex items-center gap-1"><span className="size-2 rounded-full bg-red-500" /> 驳回</span>
        <span className="inline-flex items-center gap-1"><span className="size-2 rounded-full bg-muted-foreground/40" /> 未到达</span>
      </div>
      <div className="flex flex-wrap items-center gap-2">
        {nodes.map((node, idx) => {
          const isRej = rejSet.has(node.id);
          const isAct = activeSet.has(node.id);
          const isDone = doneSet.has(node.id);
          return (
            <React.Fragment key={node.id}>
              <div
                className={cn(
                  'rounded-[10px] border px-3 py-2 text-xs',
                  isRej
                    ? 'border-red-500/50 bg-red-500/10 text-red-700 dark:text-red-300'
                    : isAct
                      ? 'border-blue-500 bg-blue-500/10 font-semibold text-blue-700 ring-2 ring-blue-500/20 dark:text-blue-300'
                      : isDone
                        ? 'border-emerald-500/40 bg-emerald-500/8 text-emerald-700 dark:text-emerald-300'
                        : 'border-border bg-muted/25 text-muted-foreground',
                )}
              >
                <div className="font-medium">{node.title}</div>
                <div className="mt-0.5 font-mono text-[10px] opacity-75">{node.type}</div>
              </div>
              {idx < nodes.length - 1 ? <IconArrowRight className="size-3.5 shrink-0 text-muted-foreground/60" /> : null}
            </React.Fragment>
          );
        })}
      </div>
    </div>
  );
}
