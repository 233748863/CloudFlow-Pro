import * as React from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Sheet, SheetContent, SheetDescription, SheetHeader, SheetTitle } from '@/components/ui/sheet';
import { Tabs, TabsContent, TabsList, TabsTrigger } from '@/components/ui/tabs';
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from '@/components/ui/select';
import { AgentCheckpoints, type CheckpointItem } from '@/components/ui/agent-checkpoints';
import { InlineDiff, type InlineDiffEntry } from '@/components/ui/inline-diff';
import { ConfirmAlertDialog } from '@/components/ui/confirm-alert';
import { toast } from '@/components/ui/toast';
import { compareFormVersions, listFormVersions, rollbackFormVersion } from '@/services/workflow';

export interface FormVersionDiffDrawerProps {
  open: boolean;
  onOpenChange: (open: boolean) => void;
  formId: string | null;
  formName?: string;
  canPublish?: boolean;
}

export function FormVersionDiffDrawer({
  open,
  onOpenChange,
  formId,
  formName,
  canPublish = false,
}: FormVersionDiffDrawerProps) {
  const queryClient = useQueryClient();
  const [fromVer, setFromVer] = React.useState<string>('');
  const [toVer, setToVer] = React.useState<string>('');
  const [rollbackVer, setRollbackVer] = React.useState<number | null>(null);

  const versionsQuery = useQuery({
    queryKey: ['workflow', 'form-versions', formId],
    queryFn: () => listFormVersions(formId!),
    enabled: open && Boolean(formId),
  });

  const versions = versionsQuery.data ?? [];

  React.useEffect(() => {
    if (versions.length >= 2) {
      setToVer(String(versions[0].versionNo));
      setFromVer(String(versions[1].versionNo));
    } else if (versions.length === 1) {
      setToVer(String(versions[0].versionNo));
      setFromVer(String(versions[0].versionNo));
    }
  }, [versions]);

  const diffQuery = useQuery({
    queryKey: ['workflow', 'form-diff', formId, fromVer, toVer],
    queryFn: () => compareFormVersions(formId!, Number(fromVer), Number(toVer)),
    enabled: open && Boolean(formId && fromVer && toVer && fromVer !== toVer),
  });

  const rollbackMutation = useMutation({
    mutationFn: ({ targetVersionNo, reason }: { targetVersionNo: number; reason: string }) =>
      rollbackFormVersion(formId!, targetVersionNo, reason || `回滚至 v${targetVersionNo}`),
    onSuccess: () => {
      toast.success('表单版本已回滚并生成新版本');
      setRollbackVer(null);
      void queryClient.invalidateQueries({ queryKey: ['workflow', 'forms'] });
      void versionsQuery.refetch();
    },
  });

  const checkpoints: CheckpointItem[] = versions.map((v, idx) => ({
    id: v.formVersionId,
    versionLabel: `v${v.versionNo}`,
    status: idx === 0 ? 'PUBLISHED' : 'HISTORY',
    isActive: idx === 0,
    isRollback: Boolean(v.isRollback),
    rollbackFromLabel: v.rollbackFromVer ? `v${v.rollbackFromVer}` : undefined,
    changeLog: v.changeLog,
    authorName: v.createBy,
    publishedAt: v.createTime?.slice(0, 16),
  }));

  const diffEntries: InlineDiffEntry[] = (diffQuery.data?.diffs ?? []).map((d) => ({
    id: d.fieldId,
    title: d.label || d.fieldId,
    group: '表单字段',
    changeType: d.changeType,
    beforeSummary: d.beforeSummary,
    afterSummary: d.afterSummary,
  }));

  return (
    <>
      <Sheet open={open} onOpenChange={onOpenChange}>
        <SheetContent side="right" className="flex w-full max-w-[760px] flex-col gap-0 p-0 sm:max-w-[760px]">
          <SheetHeader className="border-b border-border px-6 py-4">
            <SheetTitle className="text-base">{formName || '表单'} · 版本历史与字段差异</SheetTitle>
            <SheetDescription className="text-xs">
              所有已保存版本均不可变留痕，支持任意两个版本字段级差异对比与安全回滚
            </SheetDescription>
          </SheetHeader>

          <div className="flex-1 overflow-y-auto p-6">
            <Tabs defaultValue="history" className="space-y-4">
              <TabsList variant="tray">
                <TabsTrigger value="history" className="text-xs">版本演进 ({versions.length})</TabsTrigger>
                <TabsTrigger value="diff" className="text-xs">字段级差异对比</TabsTrigger>
              </TabsList>

              <TabsContent value="history">
                <AgentCheckpoints
                  items={checkpoints}
                  canRollback={canPublish}
                  onRollback={(cp) => {
                    const ver = Number(cp.versionLabel.replace('v', ''));
                    if (Number.isFinite(ver)) setRollbackVer(ver);
                  }}
                />
              </TabsContent>

              <TabsContent value="diff" className="space-y-4">
                <div className="grid grid-cols-2 gap-3 rounded-[10px] border border-border bg-muted/20 p-3">
                  <div className="space-y-1">
                    <label className="text-xs font-medium">基准版本（旧）</label>
                    <Select value={fromVer} onValueChange={setFromVer}>
                      <SelectTrigger className="h-8 text-xs">
                        <SelectValue placeholder="选择旧版本" />
                      </SelectTrigger>
                      <SelectContent>
                        {versions.map((v) => (
                          <SelectItem key={v.formVersionId} value={String(v.versionNo)}>
                            v{v.versionNo} · {v.changeLog || v.createTime?.slice(0, 10)}
                          </SelectItem>
                        ))}
                      </SelectContent>
                    </Select>
                  </div>
                  <div className="space-y-1">
                    <label className="text-xs font-medium">对比版本（新）</label>
                    <Select value={toVer} onValueChange={setToVer}>
                      <SelectTrigger className="h-8 text-xs">
                        <SelectValue placeholder="选择新版本" />
                      </SelectTrigger>
                      <SelectContent>
                        {versions.map((v) => (
                          <SelectItem key={v.formVersionId} value={String(v.versionNo)}>
                            v{v.versionNo} · {v.changeLog || v.createTime?.slice(0, 10)}
                          </SelectItem>
                        ))}
                      </SelectContent>
                    </Select>
                  </div>
                </div>

                <InlineDiff entries={diffEntries} />
              </TabsContent>
            </Tabs>
          </div>
        </SheetContent>
      </Sheet>

      <ConfirmAlertDialog
        open={rollbackVer !== null}
        onOpenChange={(o) => !o && setRollbackVer(null)}
        title={`确认回滚表单至 v${rollbackVer ?? ''}`}
        description="回滚将基于历史版本快照生成全新的最新版本号，不破坏既有在途审批单的历史快照。"
        requireReason
        confirmLabel="确认回滚"
        loading={rollbackMutation.isPending}
        onConfirm={(reason) => {
          if (rollbackVer !== null) rollbackMutation.mutate({ targetVersionNo: rollbackVer, reason });
        }}
      />
    </>
  );
}
