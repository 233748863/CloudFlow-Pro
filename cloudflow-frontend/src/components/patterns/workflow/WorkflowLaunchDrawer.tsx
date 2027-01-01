import * as React from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  IconCheck,
  IconDeviceFloppy,
  IconLoader2,
  IconRoute,
  IconSend,
} from '@tabler/icons-react';
import {
  Sheet,
  SheetContent,
  SheetDescription,
  SheetHeader,
  SheetTitle,
} from '@/components/ui/sheet';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Badge } from '@/components/ui/badge';
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from '@/components/ui/select';
import { Alert, AlertDescription } from '@/components/ui/alert';
import { AgentTrail, type AgentTrailStep } from '@/components/ui/agent-trail';
import { Skeleton } from '@/components/ui/skeleton';
import { UnifiedOrgPicker } from '@/components/patterns/org-picker/UnifiedOrgPicker';
import { toast } from '@/components/ui/toast';
import {
  getLaunchWorkspace,
  previewLaunchRoute,
  saveLaunchDraft,
  submitLaunchProcess,
} from '@/services/workflow';
import type { PreviewNodeVO } from '@/services/workflow/types';
import { FormSchemaRenderer, validateFormValues } from './FormSchemaRenderer';
import { applySchemaFormulas } from './FormulaEngine';

export interface WorkflowLaunchDrawerProps {
  open: boolean;
  onOpenChange: (open: boolean) => void;
  definitionId: string | null;
  draftId?: string | null;
  onSubmitted?: (instanceId: string) => void;
}

export function WorkflowLaunchDrawer({
  open,
  onOpenChange,
  definitionId,
  draftId: initialDraftId,
  onSubmitted,
}: WorkflowLaunchDrawerProps) {
  const queryClient = useQueryClient();
  const [title, setTitle] = React.useState('');
  const [priority, setPriority] = React.useState<'NORMAL' | 'HIGH' | 'URGENT'>('NORMAL');
  const [formData, setFormData] = React.useState<Record<string, unknown>>({});
  const [nodeAssignees, setNodeAssignees] = React.useState<Record<string, number[]>>({});
  const [extraCcUserIds, setExtraCcUserIds] = React.useState<number[]>([]);
  const [draftId, setDraftId] = React.useState<string | undefined>(initialDraftId ?? undefined);
  const [lastSavedText, setLastSavedText] = React.useState<string>('');
  const [fieldErrors, setFieldErrors] = React.useState<Record<string, string>>({});
  const [crossErrors, setCrossErrors] = React.useState<string[]>([]);
  const dirtyRef = React.useRef(false);

  const wsQuery = useQuery({
    queryKey: ['workflow', 'launch-workspace', definitionId, initialDraftId],
    queryFn: () => getLaunchWorkspace(definitionId!, initialDraftId),
    enabled: open && Boolean(definitionId),
  });

  React.useEffect(() => {
    if (!wsQuery.data) return;
    const ws = wsQuery.data;
    setTitle(ws.draft?.title || ws.defaultTitle || ws.processName);
    setFormData(applySchemaFormulas(ws.formSchema, ws.draft?.formData ?? {}));
    setNodeAssignees(ws.draft?.nodeAssignees ?? {});
    setDraftId(ws.draft?.draftId ?? initialDraftId ?? undefined);
    setLastSavedText(ws.draft?.lastSavedAt ? `草稿保存于 ${ws.draft.lastSavedAt.slice(11, 16)}` : '');
    setFieldErrors({});
    setCrossErrors([]);
    dirtyRef.current = false;
  }, [initialDraftId, wsQuery.data]);

  const [debouncedPreviewInput, setDebouncedPreviewInput] = React.useState<{
    formData: Record<string, unknown>;
    nodeAssignees: Record<string, number[]>;
  }>({ formData: {}, nodeAssignees: {} });

  React.useEffect(() => {
    if (!open || !definitionId) return;
    const timer = window.setTimeout(() => {
      setDebouncedPreviewInput({ formData, nodeAssignees });
    }, 350);
    return () => window.clearTimeout(timer);
  }, [definitionId, formData, nodeAssignees, open]);

  const routeQuery = useQuery({
    queryKey: [
      'workflow',
      'launch-route-preview',
      definitionId,
      wsQuery.data?.definitionVersionId,
      debouncedPreviewInput,
    ],
    queryFn: () =>
      previewLaunchRoute({
        definitionId: definitionId!,
        definitionVersionId: wsQuery.data?.definitionVersionId,
        formData: debouncedPreviewInput.formData,
        nodeAssignees: debouncedPreviewInput.nodeAssignees,
      }),
    enabled: open && Boolean(definitionId && wsQuery.data),
  });

  const draftMutation = useMutation({
    mutationFn: () =>
      saveLaunchDraft({
        draftId,
        definitionId: definitionId!,
        title: title.trim() || wsQuery.data?.defaultTitle,
        formData,
        nodeAssignees,
      }),
    onSuccess: (res) => {
      setDraftId(res.draftId);
      setLastSavedText(`已自动保存 ${new Date().toTimeString().slice(0, 5)}`);
      dirtyRef.current = false;
      void queryClient.invalidateQueries({ queryKey: ['workflow', 'launch-catalog'] });
      void queryClient.invalidateQueries({ queryKey: ['workflow', 'approvals'] });
    },
  });

  // 3 秒防抖自动存草稿
  React.useEffect(() => {
    if (!open || !definitionId || !wsQuery.data || !dirtyRef.current) return;
    const timer = window.setTimeout(() => {
      if (dirtyRef.current && !draftMutation.isPending) {
        draftMutation.mutate();
      }
    }, 3000);
    return () => window.clearTimeout(timer);
  }, [definitionId, draftMutation, formData, nodeAssignees, open, title, wsQuery.data]);

  const submitMutation = useMutation({
    mutationFn: () =>
      submitLaunchProcess({
        definitionId: definitionId!,
        draftId,
        title: title.trim() || wsQuery.data?.defaultTitle,
        priority,
        formData,
        nodeAssignees,
        extraCcUserIds,
      }),
    onSuccess: (res) => {
      toast.success(`申请已提交${res.processNo ? `（单号 ${res.processNo}）` : ''}`);
      void queryClient.invalidateQueries({ queryKey: ['workflow'] });
      void queryClient.invalidateQueries({ queryKey: ['stage0', 'workplace-overview'] });
      onOpenChange(false);
      onSubmitted?.(res.instanceId);
    },
  });

  const handleSubmit = () => {
    const ws = wsQuery.data;
    if (!ws) return;
    const validation = validateFormValues(ws.formSchema, formData, ws.fieldPermissions);
    setFieldErrors(validation.fieldErrors);
    setCrossErrors(validation.crossErrors);
    if (!validation.valid) {
      toast.warning('请先修正标红的必填或校验错误字段');
      return;
    }

    for (const selectNode of ws.initiatorSelectNodes ?? []) {
      const chosen = nodeAssignees[selectNode.nodeKey] ?? [];
      if (chosen.length < (selectNode.min || 1)) {
        toast.warning(`请为节点「${selectNode.nodeName}」至少选择 ${selectNode.min || 1} 名审批人`);
        return;
      }
      if (selectNode.max && chosen.length > selectNode.max) {
        toast.warning(`节点「${selectNode.nodeName}」最多选择 ${selectNode.max} 名审批人`);
        return;
      }
    }
    submitMutation.mutate();
  };

  const ws = wsQuery.data;
  const selectNodeMap = React.useMemo(() => {
    const map = new Map<string, { min: number; max: number }>();
    for (const n of ws?.initiatorSelectNodes ?? []) {
      map.set(n.nodeKey, { min: n.min || 1, max: n.max || 10 });
    }
    return map;
  }, [ws?.initiatorSelectNodes]);

  const previewSteps: AgentTrailStep[] = React.useMemo(() => {
    return (routeQuery.data?.steps ?? []).map((step: PreviewNodeVO) => {
      const selectRule = selectNodeMap.get(step.nodeKey);
      const assigneeText = step.assignees.map((a) => a.userName).join('、');
      return {
        id: step.nodeKey,
        title: step.nodeName,
        state: step.skippedByDedup ? 'skipped' : step.nodeType === 'START' ? 'done' : 'pending',
        tag: step.conditionMatchedLabel || (step.nodeType === 'HANDLING' ? '经办' : step.nodeType === 'CC' ? '抄送' : undefined),
        actorName: assigneeText || (step.initiatorSelectRequired ? '请下方自选审批人' : undefined),
        subtitle: step.skippedByDedup ? step.skipReason || '同人去重自动跳过' : undefined,
        extraSlot: step.initiatorSelectRequired ? (
          <div className="space-y-1">
            <UnifiedOrgPicker
              mode="user"
              multiple
              value={nodeAssignees[step.nodeKey] ?? []}
              placeholder={`选择审批人（${selectRule?.min ?? 1}~${selectRule?.max ?? 10}人）`}
              onChange={(val) => {
                dirtyRef.current = true;
                setNodeAssignees((prev) => ({
                  ...prev,
                  [step.nodeKey]: Array.isArray(val) ? val : val ? [val] : [],
                }));
              }}
            />
          </div>
        ) : undefined,
      };
    });
  }, [nodeAssignees, routeQuery.data?.steps, selectNodeMap]);

  return (
    <Sheet open={open} onOpenChange={onOpenChange}>
      <SheetContent side="right" className="flex w-full max-w-[1060px] flex-col gap-0 p-0 sm:max-w-[1060px]">
        <SheetHeader className="border-b border-border px-6 py-4">
          <div className="flex items-center justify-between gap-3 pr-8">
            <div className="min-w-0">
              <SheetTitle className="truncate text-base">{ws?.processName ?? '发起流程申请'}</SheetTitle>
              <SheetDescription className="mt-1 flex flex-wrap items-center gap-2 text-xs">
                <span>填写表单并实时预览审批路由</span>
                {lastSavedText ? (
                  <Badge tone="success" icon={<IconCheck className="size-3" />}>
                    {lastSavedText}
                  </Badge>
                ) : null}
              </SheetDescription>
            </div>
          </div>
        </SheetHeader>

        {wsQuery.isLoading ? (
          <div className="space-y-4 p-6">
            <Skeleton className="h-10 w-full" />
            <Skeleton className="h-48 w-full" />
          </div>
        ) : ws ? (
          <div className="grid min-h-0 flex-1 grid-cols-1 overflow-y-auto lg:grid-cols-[1fr_296px]">
            <div className="space-y-4 border-b border-border p-6 lg:border-b-0 lg:border-r">
              <div className="grid gap-3 sm:grid-cols-[1fr_140px]">
                <div className="space-y-1.5">
                  <label className="text-xs font-medium text-foreground">
                    申请标题 <span className="text-destructive">*</span>
                  </label>
                  <Input
                    value={title}
                    onChange={(e) => {
                      dirtyRef.current = true;
                      setTitle(e.target.value);
                    }}
                    placeholder="请输入申请标题"
                  />
                </div>
                <div className="space-y-1.5">
                  <label className="text-xs font-medium text-foreground">紧急程度</label>
                  <Select value={priority} onValueChange={(v) => setPriority(v as 'NORMAL' | 'HIGH' | 'URGENT')}>
                    <SelectTrigger>
                      <SelectValue />
                    </SelectTrigger>
                    <SelectContent>
                      <SelectItem value="NORMAL">普通</SelectItem>
                      <SelectItem value="HIGH">紧急</SelectItem>
                      <SelectItem value="URGENT">特急</SelectItem>
                    </SelectContent>
                  </Select>
                </div>
              </div>

              <FormSchemaRenderer
                schema={ws.formSchema}
                formId={ws.formId}
                definitionId={ws.definitionId}
                values={formData}
                fieldPermissions={ws.fieldPermissions}
                fieldErrors={fieldErrors}
                crossErrors={crossErrors}
                onChange={(next) => {
                  dirtyRef.current = true;
                  setFormData(next);
                }}
              />

              {ws.allowExtraCc ? (
                <div className="space-y-1.5 rounded-[10px] border border-border bg-muted/20 p-3">
                  <label className="text-xs font-medium text-foreground">附加抄送人（可选）</label>
                  <UnifiedOrgPicker
                    mode="user"
                    multiple
                    value={extraCcUserIds}
                    placeholder="搜索并补充抄送同事…"
                    onChange={(v) => setExtraCcUserIds(Array.isArray(v) ? v : v ? [v] : [])}
                  />
                </div>
              ) : null}
            </div>

            <div className="flex flex-col gap-3 bg-muted/15 p-5">
              <div className="flex items-center justify-between">
                <span className="flex items-center gap-1.5 text-xs font-semibold text-foreground">
                  <IconRoute className="size-4 text-primary" />
                  实时审批路径预演
                </span>
                {routeQuery.isFetching ? <IconLoader2 className="size-3.5 animate-spin text-muted-foreground" /> : null}
              </div>

              {routeQuery.data?.warnings && routeQuery.data.warnings.length > 0 ? (
                <Alert variant="warning">
                  <AlertDescription>{routeQuery.data.warnings.join('；')}</AlertDescription>
                </Alert>
              ) : null}

              <AgentTrail
                steps={previewSteps}
                compact
                emptyText="填写关键字段后将实时演算命中审批路径"
              />
            </div>
          </div>
        ) : null}

        <div className="flex items-center justify-between gap-2 border-t border-border bg-card px-6 py-3">
          <Button
            type="button"
            variant="outline"
            size="sm"
            disabled={draftMutation.isPending || !ws}
            onClick={() => draftMutation.mutate()}
          >
            {draftMutation.isPending ? (
              <IconLoader2 className="mr-1.5 size-3.5 animate-spin" />
            ) : (
              <IconDeviceFloppy className="mr-1.5 size-3.5" />
            )}
            暂存草稿
          </Button>
          <div className="flex items-center gap-2">
            <Button type="button" variant="outline" size="sm" onClick={() => onOpenChange(false)}>
              取消
            </Button>
            <Button
              type="button"
              size="sm"
              disabled={submitMutation.isPending || !ws}
              onClick={handleSubmit}
            >
              {submitMutation.isPending ? (
                <IconLoader2 className="mr-1.5 size-3.5 animate-spin" />
              ) : (
                <IconSend className="mr-1.5 size-3.5" />
              )}
              提交审批
            </Button>
          </div>
        </div>
      </SheetContent>
    </Sheet>
  );
}
