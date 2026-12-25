import * as React from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { IconDeviceFloppy, IconSend, IconTrash, IconUsers } from '@tabler/icons-react';
import {
  deleteLaunchDraft,
  getLaunchWorkspace,
  saveLaunchDraft,
  startLaunchProcess,
} from '@/services/workflow/launch';
import { Badge } from '@/components/ui/badge';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import {
  Sheet,
  SheetContent,
  SheetDescription,
  SheetFooter,
  SheetHeader,
  SheetTitle,
} from '@/components/ui/sheet';
import { Skeleton } from '@/components/ui/skeleton';
import { toast } from '@/components/ui/toast';
import { FormSchemaRenderer } from './FormSchemaRenderer';

export interface WorkflowLaunchDrawerProps {
  open: boolean;
  definitionId?: string | null;
  draftId?: string | null;
  onClose: () => void;
  onSubmitted?: (instanceId: string) => void;
}

export function WorkflowLaunchDrawer({
  open,
  definitionId,
  draftId: initialDraftId,
  onClose,
  onSubmitted,
}: WorkflowLaunchDrawerProps) {
  const queryClient = useQueryClient();

  const [title, setTitle] = React.useState('');
  const [formData, setFormData] = React.useState<Record<string, unknown>>({});
  const [nodeAssignees, setNodeAssignees] = React.useState<Record<string, number[]>>({});
  const [activeDraftId, setActiveDraftId] = React.useState<string | undefined>(
    initialDraftId ?? undefined,
  );
  const [lockVersion, setLockVersion] = React.useState<number | undefined>(undefined);

  const workspaceQuery = useQuery({
    queryKey: ['workflow', 'launch-workspace', definitionId, initialDraftId],
    queryFn: () => getLaunchWorkspace(definitionId!, initialDraftId),
    enabled: open && Boolean(definitionId),
  });

  const ws = workspaceQuery.data;

  React.useEffect(() => {
    if (!ws) return;
    if (ws.draft) {
      setTitle(ws.draft.title || `${ws.processName}申请`);
      setFormData(ws.draft.formData ?? {});
      const converted: Record<string, number[]> = {};
      for (const [k, list] of Object.entries(ws.draft.nodeAssignees ?? {})) {
        converted[k] = (list ?? []).map((id) => Number(id)).filter((n) => Number.isFinite(n) && n > 0);
      }
      setNodeAssignees(converted);
      setActiveDraftId(ws.draft.draftId);
      setLockVersion(ws.draft.lockVersion);
    } else {
      setTitle(`${ws.processName}申请`);
      setFormData({});
      setNodeAssignees({});
      setActiveDraftId(initialDraftId ?? undefined);
      setLockVersion(undefined);
    }
  }, [ws, initialDraftId]);

  const editableFields = React.useMemo(() => {
    const perms = ws?.fieldPermissions ?? [];
    if (perms.length === 0) return undefined;
    return perms.filter((p) => p.visibleFlag && p.editableFlag).map((p) => p.fieldId);
  }, [ws?.fieldPermissions]);

  const requiredFields = React.useMemo(() => {
    const perms = ws?.fieldPermissions ?? [];
    if (perms.length === 0) return undefined;
    return perms.filter((p) => p.requiredFlag).map((p) => p.fieldId);
  }, [ws?.fieldPermissions]);

  const saveDraftMutation = useMutation({
    mutationFn: () =>
      saveLaunchDraft({
        draftId: activeDraftId,
        definitionId: ws!.definitionId,
        expectedVersion: lockVersion,
        loadedContextHash: ws?.contextHash,
        title: title.trim() || `${ws!.processName}草稿`,
        formData,
        nodeAssignees,
      }),
    onSuccess: (res) => {
      setActiveDraftId(res.draftId);
      setLockVersion(res.lockVersion);
      toast({ message: '草稿已保存', state: 'success' });
      void queryClient.invalidateQueries({ queryKey: ['workflow'] });
      void queryClient.invalidateQueries({ queryKey: ['stage0', 'approval-tasks'] });
    },
    onError: (err) => toast({ message: err instanceof Error ? err.message : '保存草稿失败', state: 'error' }),
  });

  const deleteDraftMutation = useMutation({
    mutationFn: () => deleteLaunchDraft(activeDraftId!, lockVersion),
    onSuccess: () => {
      setActiveDraftId(undefined);
      setLockVersion(undefined);
      toast({ message: '草稿已删除', state: 'success' });
      void queryClient.invalidateQueries({ queryKey: ['workflow'] });
      void queryClient.invalidateQueries({ queryKey: ['stage0', 'approval-tasks'] });
      onClose();
    },
    onError: (err) => toast({ message: err instanceof Error ? err.message : '删除草稿失败', state: 'error' }),
  });

  const submitMutation = useMutation({
    mutationFn: () =>
      startLaunchProcess({
        definitionId: ws!.definitionId,
        processDefKey: ws!.processDefKey,
        draftId: activeDraftId,
        expectedVersion: lockVersion,
        variables: { ...formData, title: title.trim() || `${ws!.processName}申请` },
        nodeAssignees: Object.keys(nodeAssignees).length > 0 ? nodeAssignees : undefined,
      }),
    onSuccess: (res) => {
      toast({ message: `流程已发起（单号：${res.processNo || res.instanceId}）`, state: 'success' });
      void queryClient.invalidateQueries({ queryKey: ['workflow'] });
      void queryClient.invalidateQueries({ queryKey: ['stage0', 'approval-tasks'] });
      onSubmitted?.(res.instanceId);
      onClose();
    },
    onError: (err) => toast({ message: err instanceof Error ? err.message : '发起流程失败', state: 'error' }),
  });

  const toggleCandidate = (nodeKey: string, userIdNum: number, multiple: boolean) => {
    setNodeAssignees((prev) => {
      const curr = prev[nodeKey] ?? [];
      if (multiple) {
        const next = curr.includes(userIdNum)
          ? curr.filter((id) => id !== userIdNum)
          : [...curr, userIdNum];
        return { ...prev, [nodeKey]: next };
      }
      return { ...prev, [nodeKey]: curr.includes(userIdNum) ? [] : [userIdNum] };
    });
  };

  const busy = saveDraftMutation.isPending || deleteDraftMutation.isPending || submitMutation.isPending;

  return (
    <Sheet open={open} onOpenChange={(nextOpen) => !nextOpen && onClose()}>
      <SheetContent side="right" size="lg" className="p-0">
        {workspaceQuery.isLoading ? (
          <div className="space-y-4 p-5">
            <Skeleton className="h-7 w-64" />
            <Skeleton className="h-48 w-full" />
            <Skeleton className="h-32 w-full" />
          </div>
        ) : ws ? (
          <>
            <SheetHeader>
              <div className="flex items-center gap-2">
                <SheetTitle>{ws.processName}</SheetTitle>
                {ws.version ? <Badge tone="neutral">v{ws.version}</Badge> : null}
                {activeDraftId ? <Badge tone="warning">草稿续填</Badge> : null}
              </div>
              <SheetDescription>
                {ws.description || `表单：${ws.formName || ws.processDefKey}`}
              </SheetDescription>
            </SheetHeader>

            <div className="min-h-0 flex-1 space-y-4 overflow-y-auto bg-[#F8FAFC]/60 p-5">
              {/* 流程标题 */}
              <div className="rounded-[8px] border border-border bg-card p-4">
                <label className="mb-1.5 block text-xs font-semibold text-foreground">
                  申请标题 <span className="text-rose-500">*</span>
                </label>
                <Input
                  value={title}
                  onChange={(e) => setTitle(e.target.value)}
                  placeholder={`请输入${ws.processName}申请标题`}
                />
              </div>

              {/* 表单填写区 */}
              <div className="rounded-[8px] border border-border bg-card p-4">
                <div className="mb-3 flex items-center justify-between">
                  <span className="text-[13px] font-semibold text-foreground">
                    {ws.formName || '申请表单'}
                  </span>
                  {ws.formVersion ? <Badge tone="neutral">表单 v{ws.formVersion}</Badge> : null}
                </div>
                <FormSchemaRenderer
                  fields={ws.fields}
                  value={formData}
                  onChange={setFormData}
                  editableFields={editableFields}
                  requiredFields={requiredFields}
                  uploadContext={{ definitionId: ws.definitionId, draftId: activeDraftId }}
                />
              </div>

              {/* 发起人自选审批人节点 */}
              {(ws.assigneeNodes ?? []).length > 0 ? (
                <div className="rounded-[8px] border border-border bg-card p-4">
                  <div className="mb-3 flex items-center gap-1.5 text-[13px] font-semibold text-foreground">
                    <IconUsers className="size-4 text-primary" stroke={1.75} />
                    <span>自选审批节点处理人</span>
                  </div>
                  <div className="space-y-3">
                    {(ws.assigneeNodes ?? []).map((node) => {
                      const selectedIds = nodeAssignees[node.nodeKey] ?? [];
                      return (
                        <div
                          key={node.nodeKey}
                          className="rounded-[6px] border border-border/80 bg-slate-50/70 p-3 text-xs"
                        >
                          <div className="mb-2 flex items-center justify-between">
                            <span className="font-medium text-foreground">{node.nodeName}</span>
                            <Badge tone="neutral">{node.multiple ? '多选' : '单选'}</Badge>
                          </div>
                          {node.candidates.length > 0 ? (
                            <div className="flex flex-wrap gap-1.5">
                              {node.candidates.map((cand) => {
                                const uid = Number(cand.userId);
                                const active = selectedIds.includes(uid);
                                return (
                                  <button
                                    key={cand.userId}
                                    type="button"
                                    onClick={() => toggleCandidate(node.nodeKey, uid, node.multiple)}
                                    className={
                                      active
                                        ? 'rounded-[5px] border border-primary bg-primary/10 px-2.5 py-1 font-medium text-primary'
                                        : 'rounded-[5px] border border-border bg-card px-2.5 py-1 text-slate-600 hover:border-slate-300'
                                    }
                                  >
                                    {cand.userName}
                                  </button>
                                );
                              })}
                            </div>
                          ) : (
                            <Input
                              value={selectedIds.join(',')}
                              onChange={(e) => {
                                const nums = e.target.value
                                  .split(/[,，\s]+/)
                                  .map((v) => Number(v.trim()))
                                  .filter((n) => Number.isFinite(n) && n > 0);
                                setNodeAssignees((prev) => ({ ...prev, [node.nodeKey]: nums }));
                              }}
                              placeholder="输入审批人用户 ID（多个逗号分隔）"
                            />
                          )}
                        </div>
                      );
                    })}
                  </div>
                </div>
              ) : null}
            </div>

            <SheetFooter className="flex items-center justify-between bg-card">
              <div>
                {activeDraftId ? (
                  <Button
                    type="button"
                    variant="ghost"
                    size="default"
                    disabled={busy}
                    onClick={() => deleteDraftMutation.mutate()}
                    className="text-rose-600 hover:text-rose-700"
                  >
                    <IconTrash className="size-3.5" stroke={1.75} />
                    <span>删除草稿</span>
                  </Button>
                ) : null}
              </div>
              <div className="flex items-center gap-2">
                <Button
                  type="button"
                  variant="outline"
                  size="default"
                  disabled={busy}
                  onClick={() => saveDraftMutation.mutate()}
                >
                  <IconDeviceFloppy className="size-3.5" stroke={1.75} />
                  <span>存为草稿</span>
                </Button>
                <Button
                  type="button"
                  size="default"
                  disabled={busy}
                  onClick={() => submitMutation.mutate()}
                >
                  <IconSend className="size-3.5" stroke={1.75} />
                  <span>立即提交</span>
                </Button>
              </div>
            </SheetFooter>
          </>
        ) : (
          <div className="p-6 text-center text-xs text-muted-foreground">
            未找到对应的流程定义
          </div>
        )}
      </SheetContent>
    </Sheet>
  );
}
