import * as React from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Sheet, SheetContent, SheetDescription, SheetHeader, SheetTitle } from '@/components/ui/sheet';
import { Tabs, TabsContent, TabsList, TabsTrigger } from '@/components/ui/tabs';
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from '@/components/ui/select';
import { RadioGroup } from '@/components/ui/radio-group';
import { Badge } from '@/components/ui/badge';
import { Alert, AlertDescription } from '@/components/ui/alert';
import { AgentCheckpoints, type CheckpointItem } from '@/components/ui/agent-checkpoints';
import { InlineDiff, type InlineDiffEntry } from '@/components/ui/inline-diff';
import { StepperForm } from '@/components/ui/stepper-form';
import { ConfirmAlertDialog } from '@/components/ui/confirm-alert';
import { toast } from '@/components/ui/toast';
import {
  analyzeHotMigration,
  compareDefinitionVersions,
  executeHotMigration,
  listDefinitionVersions,
  listHotMigrationHistory,
  rollbackDefinitionVersion,
} from '@/services/workflow';
import type { DefinitionItemVO, HotMigrateAnalyzeVO } from '@/services/workflow/types';

export interface VersionGovernanceDrawerProps {
  open: boolean;
  onOpenChange: (open: boolean) => void;
  definition: DefinitionItemVO | null;
  canPublish?: boolean;
  canMigrate?: boolean;
}

export function VersionGovernanceDrawer({
  open,
  onOpenChange,
  definition,
  canPublish = false,
  canMigrate = false,
}: VersionGovernanceDrawerProps) {
  const queryClient = useQueryClient();
  const defId = definition?.definitionId ?? '';

  const [fromVer, setFromVer] = React.useState('');
  const [toVer, setToVer] = React.useState('');
  const [rollbackTarget, setRollbackTarget] = React.useState<number | null>(null);

  // 热迁移 3 步向导状态
  const [migStep, setMigStep] = React.useState(0);
  const [migFromVer, setMigFromVer] = React.useState('');
  const [migToVer, setMigToVer] = React.useState('');
  const [migAnalysis, setMigAnalysis] = React.useState<HotMigrateAnalyzeVO | null>(null);
  const [migMode, setMigMode] = React.useState<'COMPATIBLE' | 'FORCE_REMAP' | 'RESTART'>('COMPATIBLE');
  const [nodeMapping, setNodeMapping] = React.useState<Record<string, string>>({});
  const [migConfirmOpen, setMigConfirmOpen] = React.useState(false);

  const versionsQuery = useQuery({
    queryKey: ['workflow', 'def-versions', defId],
    queryFn: () => listDefinitionVersions(defId),
    enabled: open && Boolean(defId),
  });

  const migHistoryQuery = useQuery({
    queryKey: ['workflow', 'hot-mig-history', defId],
    queryFn: () => listHotMigrationHistory(defId),
    enabled: open && Boolean(defId),
  });

  const versions = versionsQuery.data ?? [];
  const publishedVersions = versions.filter((v) => v.status !== 'DRAFT');

  React.useEffect(() => {
    if (versions.length >= 2) {
      setToVer(String(versions[0].versionNo));
      setFromVer(String(versions[1].versionNo));
    } else if (versions.length === 1) {
      setToVer(String(versions[0].versionNo));
      setFromVer(String(versions[0].versionNo));
    }
    if (publishedVersions.length >= 2) {
      setMigToVer(String(publishedVersions[0].versionNo));
      setMigFromVer(String(publishedVersions[1].versionNo));
    }
    setMigStep(0);
    setMigAnalysis(null);
  }, [open, versions.length]);

  const diffQuery = useQuery({
    queryKey: ['workflow', 'def-diff', defId, fromVer, toVer],
    queryFn: () => compareDefinitionVersions(defId, Number(fromVer), Number(toVer)),
    enabled: open && Boolean(defId && fromVer && toVer && fromVer !== toVer),
  });

  const rollbackMutation = useMutation({
    mutationFn: ({ targetVersionNo, reason }: { targetVersionNo: number; reason: string }) =>
      rollbackDefinitionVersion(defId, targetVersionNo, reason),
    onSuccess: (created) => {
      toast.success(`已安全回滚并发布新版本 v${created.versionNo}`);
      setRollbackTarget(null);
      void queryClient.invalidateQueries({ queryKey: ['workflow'] });
      void versionsQuery.refetch();
    },
  });

  const analyzeMutation = useMutation({
    mutationFn: () => analyzeHotMigration(defId, Number(migFromVer), Number(migToVer)),
    onSuccess: (res) => {
      setMigAnalysis(res);
      setMigStep(1);
    },
  });

  const executeMigMutation = useMutation({
    mutationFn: () =>
      executeHotMigration(defId, {
        fromVersionNo: Number(migFromVer),
        toVersionNo: Number(migToVer),
        migrationMode: migMode,
        nodeMapping: migMode === 'FORCE_REMAP' ? nodeMapping : undefined,
      }),
    onSuccess: (log) => {
      toast.success(`热迁移完成：成功 ${log.migratedCount}，跳过 ${log.skippedCount}，失败 ${log.failedCount}`);
      setMigConfirmOpen(false);
      setMigStep(0);
      setMigAnalysis(null);
      void queryClient.invalidateQueries({ queryKey: ['workflow'] });
      void versionsQuery.refetch();
      void migHistoryQuery.refetch();
    },
  });

  const checkpoints: CheckpointItem[] = versions.map((v) => ({
    id: v.versionId,
    versionLabel: `v${v.versionNo}`,
    semanticVersion: v.semanticVersion,
    status: v.status,
    isActive: v.versionId === definition?.activeVersionId,
    isRollback: Boolean(v.isRollback),
    rollbackFromLabel: v.rollbackFromVer ? `v${v.rollbackFromVer}` : undefined,
    changeType: v.changeType,
    changeLog: v.changeLog,
    authorName: v.publishedByName,
    publishedAt: v.publishedAt?.slice(0, 16) ?? v.createTime?.slice(0, 16),
    runningCount: v.runningInstanceCount,
  }));

  const diffEntries: InlineDiffEntry[] = React.useMemo(() => {
    const d = diffQuery.data;
    if (!d) return [];
    return [
      ...d.nodeDiffs.map((x) => ({
        id: x.targetId,
        title: x.targetName,
        group: '流程节点',
        changeType: x.changeType,
        beforeSummary: x.beforeSummary,
        afterSummary: x.afterSummary,
      })),
      ...d.edgeDiffs.map((x) => ({
        id: x.targetId,
        title: x.targetName,
        group: '分支条件',
        changeType: x.changeType,
        beforeSummary: x.beforeSummary,
        afterSummary: x.afterSummary,
      })),
      ...d.permissionDiffs.map((x) => ({
        id: x.targetId,
        title: x.targetName,
        group: '字段权限',
        changeType: x.changeType,
        beforeSummary: x.beforeSummary,
        afterSummary: x.afterSummary,
      })),
      ...d.settingDiffs.map((x) => ({
        id: x.targetId,
        title: x.targetName,
        group: '全局策略',
        changeType: x.changeType,
        beforeSummary: x.beforeSummary,
        afterSummary: x.afterSummary,
      })),
    ];
  }, [diffQuery.data]);

  return (
    <>
      <Sheet open={open} onOpenChange={onOpenChange}>
        <SheetContent side="right" className="flex w-full max-w-[860px] flex-col gap-0 p-0 sm:max-w-[860px]">
          <SheetHeader className="border-b border-border px-6 py-4">
            <SheetTitle className="text-base">{definition?.processName ?? '流程'} · 版本治理与在途热迁移</SheetTitle>
            <SheetDescription className="text-xs">
              {definition?.processKey} · 不可变版本轨迹、结构化差异对比及在途运行实例平滑热迁移
            </SheetDescription>
          </SheetHeader>

          <div className="flex-1 overflow-y-auto p-6">
            <Tabs defaultValue="versions" className="space-y-4">
              <TabsList variant="tray">
                <TabsTrigger value="versions" className="text-xs">版本演进 ({versions.length})</TabsTrigger>
                <TabsTrigger value="diff" className="text-xs">结构差异对比</TabsTrigger>
                <TabsTrigger value="migrate" className="text-xs">在途热迁移向导</TabsTrigger>
              </TabsList>

              <TabsContent value="versions">
                <AgentCheckpoints
                  items={checkpoints}
                  canRollback={canPublish}
                  onRollback={(cp) => {
                    const ver = Number(cp.versionLabel.replace('v', ''));
                    if (Number.isFinite(ver)) setRollbackTarget(ver);
                  }}
                />
              </TabsContent>

              <TabsContent value="diff" className="space-y-4">
                <div className="grid grid-cols-2 gap-3 rounded-[10px] border border-border bg-muted/20 p-3">
                  <div className="space-y-1">
                    <label className="text-xs font-medium">基准版本（旧）</label>
                    <Select value={fromVer} onValueChange={setFromVer}>
                      <SelectTrigger className="h-8 text-xs">
                        <SelectValue placeholder="选择基准版本" />
                      </SelectTrigger>
                      <SelectContent>
                        {versions.map((v) => (
                          <SelectItem key={v.versionId} value={String(v.versionNo)}>
                            v{v.versionNo} · {v.semanticVersion || v.status}
                          </SelectItem>
                        ))}
                      </SelectContent>
                    </Select>
                  </div>
                  <div className="space-y-1">
                    <label className="text-xs font-medium">对比版本（新）</label>
                    <Select value={toVer} onValueChange={setToVer}>
                      <SelectTrigger className="h-8 text-xs">
                        <SelectValue placeholder="选择对比版本" />
                      </SelectTrigger>
                      <SelectContent>
                        {versions.map((v) => (
                          <SelectItem key={v.versionId} value={String(v.versionNo)}>
                            v{v.versionNo} · {v.semanticVersion || v.status}
                          </SelectItem>
                        ))}
                      </SelectContent>
                    </Select>
                  </div>
                </div>
                <InlineDiff entries={diffEntries} />
              </TabsContent>

              <TabsContent value="migrate" className="space-y-5">
                {!canMigrate ? (
                  <Alert variant="warning">
                    <AlertDescription>您没有执行在途热迁移的权限（workflow:definition:migrate）。</AlertDescription>
                  </Alert>
                ) : (
                  <StepperForm
                    activeIndex={migStep}
                    loading={analyzeMutation.isPending || executeMigMutation.isPending}
                    steps={[
                      { key: 'pick', title: '选择源与目标版本', description: '检查源版本在途运行实例' },
                      { key: 'analyze', title: '兼容性与节点映射', description: '确认删除节点映射关系' },
                      { key: 'exec', title: '选择策略并执行', description: '二次确认并落审计日志' },
                    ]}
                    canNext={
                      migStep === 0
                        ? Boolean(migFromVer && migToVer && migFromVer !== migToVer)
                        : Boolean(migAnalysis)
                    }
                    nextLabel={migStep === 0 ? '分析兼容性' : '下一步'}
                    finishLabel="确认执行热迁移"
                    onStepChange={(idx) => {
                      if (idx === 1 && migStep === 0) {
                        analyzeMutation.mutate();
                      } else {
                        setMigStep(idx);
                      }
                    }}
                    onFinish={() => setMigConfirmOpen(true)}
                  >
                    {migStep === 0 ? (
                      <div className="grid gap-3 sm:grid-cols-2">
                        <div className="space-y-1.5">
                          <label className="text-xs font-medium">源版本（含在途实例）</label>
                          <Select value={migFromVer} onValueChange={setMigFromVer}>
                            <SelectTrigger>
                              <SelectValue placeholder="选择旧版本" />
                            </SelectTrigger>
                            <SelectContent>
                              {publishedVersions.map((v) => (
                                <SelectItem key={v.versionId} value={String(v.versionNo)}>
                                  v{v.versionNo} · {v.semanticVersion} (在途 {v.runningInstanceCount})
                                </SelectItem>
                              ))}
                            </SelectContent>
                          </Select>
                        </div>
                        <div className="space-y-1.5">
                          <label className="text-xs font-medium">目标已发布版本</label>
                          <Select value={migToVer} onValueChange={setMigToVer}>
                            <SelectTrigger>
                              <SelectValue placeholder="选择目标新版本" />
                            </SelectTrigger>
                            <SelectContent>
                              {publishedVersions.map((v) => (
                                <SelectItem key={v.versionId} value={String(v.versionNo)}>
                                  v{v.versionNo} · {v.semanticVersion}
                                </SelectItem>
                              ))}
                            </SelectContent>
                          </Select>
                        </div>
                      </div>
                    ) : migStep === 1 && migAnalysis ? (
                      <div className="space-y-3">
                        <div className="grid grid-cols-3 gap-2.5">
                          <div className="rounded-[10px] border border-border bg-card p-3">
                            <div className="text-[11px] text-muted-foreground">源版本在途实例</div>
                            <div className="mt-1 font-mono text-xl font-semibold">{migAnalysis.totalRunning}</div>
                          </div>
                          <div className="rounded-[10px] border border-emerald-500/35 bg-emerald-500/5 p-3">
                            <div className="text-[11px] text-muted-foreground">平滑兼容可直迁</div>
                            <div className="mt-1 font-mono text-xl font-semibold text-emerald-600">
                              {migAnalysis.compatibleCount}
                            </div>
                          </div>
                          <div className="rounded-[10px] border border-amber-500/35 bg-amber-500/5 p-3">
                            <div className="text-[11px] text-muted-foreground">需映射 / 重置</div>
                            <div className="mt-1 font-mono text-xl font-semibold text-amber-600">
                              {migAnalysis.needRemapCount}
                            </div>
                          </div>
                        </div>
                        {migAnalysis.missingNodeKeys.length > 0 ? (
                          <div className="space-y-2 rounded-[10px] border border-border bg-muted/20 p-3">
                            <div className="text-xs font-semibold">缺失节点映射配置（旧节点已在新版移除）</div>
                            {migAnalysis.missingNodeKeys.map((oldKey) => (
                              <div key={oldKey} className="flex items-center gap-2 text-xs">
                                <Badge tone="neutral" className="font-mono">{oldKey}</Badge>
                                <span className="text-muted-foreground">→</span>
                                <Select
                                  value={nodeMapping[oldKey] ?? ''}
                                  onValueChange={(v) => setNodeMapping((prev) => ({ ...prev, [oldKey]: v }))}
                                >
                                  <SelectTrigger className="h-8 flex-1 text-xs">
                                    <SelectValue placeholder="选择目标新节点" />
                                  </SelectTrigger>
                                  <SelectContent>
                                    {migAnalysis.targetNodes.map((tn) => (
                                      <SelectItem key={tn.nodeKey} value={tn.nodeKey}>
                                        {tn.nodeName} ({tn.nodeKey})
                                      </SelectItem>
                                    ))}
                                  </SelectContent>
                                </Select>
                              </div>
                            ))}
                          </div>
                        ) : null}
                      </div>
                    ) : (
                      <RadioGroup
                        variant="card"
                        orientation="vertical"
                        value={migMode}
                        onChange={(v) => setMigMode(v as 'COMPATIBLE' | 'FORCE_REMAP' | 'RESTART')}
                        options={[
                          { value: 'COMPATIBLE', label: '仅平滑迁移兼容实例（推荐）', description: '当前停留节点在新版存在的实例立即切换，不兼容实例保持原版本继续走完' },
                          { value: 'FORCE_REMAP', label: '按节点映射强制迁移', description: '将停留在已删除节点的实例按映射表跳转至目标节点重新生成待办' },
                          { value: 'RESTART', label: '全部重启至新版本起点', description: '取消当前在途待办，按新版本从首个审批节点重新流转' },
                        ]}
                      />
                    )}
                  </StepperForm>
                )}

                {(migHistoryQuery.data?.length ?? 0) > 0 ? (
                  <div className="space-y-2 border-t border-border pt-4">
                    <div className="text-xs font-semibold text-foreground">历史热迁移审计记录</div>
                    <div className="space-y-1.5">
                      {migHistoryQuery.data!.map((h) => (
                        <div
                          key={h.id}
                          className="flex flex-wrap items-center justify-between gap-2 rounded-[8px] border border-border bg-card px-3 py-2 text-xs"
                        >
                          <span>
                            v{h.fromVersionNo} → v{h.toVersionNo} ({h.migrationMode})
                          </span>
                          <span className="font-mono text-muted-foreground">
                            成功 {h.migratedCount} / 跳过 {h.skippedCount} / 失败 {h.failedCount} · {h.executedAt?.slice(0, 16)}
                          </span>
                        </div>
                      ))}
                    </div>
                  </div>
                ) : null}
              </TabsContent>
            </Tabs>
          </div>
        </SheetContent>
      </Sheet>

      <ConfirmAlertDialog
        open={rollbackTarget !== null}
        onOpenChange={(o) => !o && setRollbackTarget(null)}
        title={`确认回滚至 v${rollbackTarget ?? ''}`}
        description="回滚将以历史版本快照发布全新的线上版本号，既有在途实例继续按原版本快照稳定执行。"
        requireReason
        confirmLabel="确认回滚"
        loading={rollbackMutation.isPending}
        onConfirm={(reason) => {
          if (rollbackTarget !== null) rollbackMutation.mutate({ targetVersionNo: rollbackTarget, reason });
        }}
      />

      <ConfirmAlertDialog
        open={migConfirmOpen}
        onOpenChange={setMigConfirmOpen}
        title="确认执行在途实例热迁移"
        description={`将把 v${migFromVer} 的在途实例按 ${migMode} 模式迁移至 v${migToVer}。`}
        alertMessage="热迁移操作将实时变更在途审批实例绑定版本并写入不可变审计日志。"
        confirmLabel="确认迁移"
        loading={executeMigMutation.isPending}
        onConfirm={() => executeMigMutation.mutate()}
      />
    </>
  );
}
