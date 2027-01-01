import * as React from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  IconAlertTriangle,
  IconBellRinging,
  IconCheck,
  IconCode,
  IconDeviceFloppy,
  IconExternalLink,
  IconRefresh,
  IconX,
} from '@tabler/icons-react';
import { Tabs, TabsContent, TabsList, TabsTrigger } from '@/components/ui/tabs';
import { GroupedTable, type GroupedTableColumn, type GroupedTableGroup } from '@/components/ui/grouped-table';
import { CrmTable, type CrmTableColumn } from '@/components/ui/crm-table';
import { Badge } from '@/components/ui/badge';
import { Button } from '@/components/ui/button';
import { Checkbox } from '@/components/ui/checkbox';
import { Input } from '@/components/ui/input';
import { Switch } from '@/components/ui/switch';
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from '@/components/ui/select';
import { Sheet, SheetContent, SheetDescription, SheetHeader, SheetTitle } from '@/components/ui/sheet';
import { RootCauseTree } from '@/components/ui/root-cause-tree';
import { CodeBlockClean } from '@/components/ui/code-block-clean';
import { ConfirmAlertDialog } from '@/components/ui/confirm-alert';
import { Pagination } from '@/components/ui/pagination';
import { toast } from '@/components/ui/toast';
import { useAuth } from '@/context/AuthContext';
import {
  batchReplayDlq,
  handleMonitorAlert,
  ignoreDlqItem,
  listMonitorAlerts,
  listMonitorDlq,
  listSlaRules,
  replayDlqItem,
  saveSlaRules,
} from '@/services/workflow';
import type { AlertItemVO, DlqItemVO, SlaRuleVO } from '@/services/workflow/types';

export interface AlertDlqSlaTabProps {
  onOpenInstance: (instanceId: string) => void;
}

const CATEGORY_LABELS: Record<string, { label: string; tone: 'danger' | 'warning' | 'info' }> = {
  SLA_TIMEOUT: { label: 'SLA 超时告警', tone: 'warning' },
  ENGINE_ANOMALY: { label: '引擎异常诊断', tone: 'danger' },
  BIZ_RECONCILE: { label: '跨服务业务对账', tone: 'info' },
};

export function AlertDlqSlaTab({ onOpenInstance }: AlertDlqSlaTabProps) {
  const { hasPermission } = useAuth();
  const queryClient = useQueryClient();

  const canHandleAlert = hasPermission('workflow:alert:handle');
  const canReplayDlq = hasPermission('workflow:dlq:replay');
  const canManageSla = hasPermission('workflow:sla:manage');

  const [alertPage, setAlertPage] = React.useState(1);
  const [resolvedFilter, setResolvedFilter] = React.useState<string>('0');
  const [selectedAlert, setSelectedAlert] = React.useState<AlertItemVO | null>(null);

  const [dlqPage, setDlqPage] = React.useState(1);
  const [selectedDlqIds, setSelectedDlqIds] = React.useState<number[]>([]);
  const [inspectDlq, setInspectDlq] = React.useState<DlqItemVO | null>(null);
  const [dlqConfirm, setDlqConfirm] = React.useState<{ mode: 'REPLAY' | 'BATCH_REPLAY' | 'IGNORE'; item?: DlqItemVO } | null>(null);

  const [slaDraft, setSlaDraft] = React.useState<SlaRuleVO[]>([]);

  const alertsQuery = useQuery({
    queryKey: ['workflow', 'monitor', 'alerts', resolvedFilter, alertPage],
    queryFn: () =>
      listMonitorAlerts({
        resolvedFlag: resolvedFilter === 'ALL' ? undefined : Number(resolvedFilter),
        pageNum: alertPage,
        pageSize: 20,
      }),
  });

  const dlqQuery = useQuery({
    queryKey: ['workflow', 'monitor', 'dlq', dlqPage],
    queryFn: () => listMonitorDlq({ pageNum: dlqPage, pageSize: 20 }),
  });

  const slaQuery = useQuery({
    queryKey: ['workflow', 'monitor', 'sla-rules'],
    queryFn: listSlaRules,
  });

  React.useEffect(() => {
    if (slaQuery.data) setSlaDraft(slaQuery.data);
  }, [slaQuery.data]);

  const handleAlertMut = useMutation({
    mutationFn: ({ alertId, action, note }: { alertId: number; action: 'URGE' | 'ESCALATE' | 'RETRY' | 'MANUAL_CLOSE'; note?: string }) =>
      handleMonitorAlert(alertId, { action, note }),
    onSuccess: () => {
      toast.success('告警处置已生效');
      setSelectedAlert(null);
      void queryClient.invalidateQueries({ queryKey: ['workflow', 'monitor'] });
    },
  });

  const replayMut = useMutation({
    mutationFn: async (reason: string) => {
      if (dlqConfirm?.mode === 'REPLAY' && dlqConfirm.item) {
        await replayDlqItem(dlqConfirm.item.id);
        return '死信记录已安全重放';
      }
      if (dlqConfirm?.mode === 'BATCH_REPLAY') {
        const count = await batchReplayDlq(selectedDlqIds);
        setSelectedDlqIds([]);
        return `已批量重放 ${count} 条死信记录`;
      }
      if (dlqConfirm?.mode === 'IGNORE' && dlqConfirm.item) {
        await ignoreDlqItem(dlqConfirm.item.id, reason);
        return '死信记录已标记忽略';
      }
      return '';
    },
    onSuccess: (msg) => {
      if (msg) toast.success(msg);
      setDlqConfirm(null);
      void queryClient.invalidateQueries({ queryKey: ['workflow', 'monitor'] });
    },
  });

  const saveSlaMut = useMutation({
    mutationFn: () => saveSlaRules(slaDraft),
    onSuccess: (saved) => {
      setSlaDraft(saved);
      toast.success('多级 SLA 升级链规则已保存');
      void queryClient.invalidateQueries({ queryKey: ['workflow', 'monitor', 'sla-rules'] });
    },
  });

  const alertGroups: GroupedTableGroup<AlertItemVO>[] = React.useMemo(() => {
    const items = alertsQuery.data?.items ?? [];
    const byCat = new Map<string, AlertItemVO[]>();
    for (const a of items) {
      const k = a.alertCategory || 'SLA_TIMEOUT';
      const arr = byCat.get(k) ?? [];
      arr.push(a);
      byCat.set(k, arr);
    }
    return Array.from(byCat.entries()).map(([k, list]) => ({
      key: k,
      label: CATEGORY_LABELS[k]?.label ?? k,
      tone: CATEGORY_LABELS[k]?.tone ?? 'warning',
      items: list,
    }));
  }, [alertsQuery.data?.items]);

  const alertCols: GroupedTableColumn<AlertItemVO>[] = [
    {
      key: 'summary',
      title: '告警摘要 / 实例',
      render: (row) => (
        <div>
          <div className="flex items-center gap-1.5 font-medium text-foreground">
            <IconAlertTriangle className="size-3.5 shrink-0 text-amber-500" />
            <span>{row.summary}</span>
          </div>
          <div className="mt-0.5 flex items-center gap-2 text-[11px] text-muted-foreground">
            <span>{row.processName || row.processKey}</span>
            {row.nodeName ? <span>· {row.nodeName}</span> : null}
            {row.assigneeName ? <span>· 处理人 {row.assigneeName}</span> : null}
          </div>
        </div>
      ),
    },
    {
      key: 'severity',
      title: '级别',
      width: 90,
      render: (row) => (
        <Badge tone="neutral"
          className={
            row.severity === 'CRITICAL' || row.severity === 'HIGH'
              ? 'h-5 bg-red-500/12 text-[10px] text-red-700'
              : 'h-5 bg-amber-500/12 text-[10px] text-amber-700'
          }
        >
          {row.severity}
        </Badge>
      ),
    },
    {
      key: 'time',
      title: '告警时间',
      width: 140,
      render: (row) => <span className="font-mono text-xs text-muted-foreground">{row.alertTime?.slice(5, 16) ?? '-'}</span>,
    },
    {
      key: 'actions',
      title: '操作',
      width: 180,
      align: 'right',
      render: (row) => (
        <div className="flex items-center justify-end gap-1" onClick={(e) => e.stopPropagation()}>
          {row.instanceId ? (
            <Button
              type="button"
              variant="ghost"
              size="sm"
              className="h-7 px-2 text-xs text-primary"
              onClick={() => onOpenInstance(row.instanceId!)}
            >
              <IconExternalLink className="mr-1 size-3.5" />
              实例
            </Button>
          ) : null}
          <Button type="button" variant="outline" size="sm" className="h-7 px-2 text-xs" onClick={() => setSelectedAlert(row)}>
            根因诊断
          </Button>
        </div>
      ),
    },
  ];

  const dlqCols: CrmTableColumn<DlqItemVO>[] = [
    {
      key: '_sel',
      title: '',
      width: 40,
      render: (row) =>
        row.status === 'PENDING' ? (
          <div onClick={(e) => e.stopPropagation()}>
            <Checkbox
              checked={selectedDlqIds.includes(row.id)}
              onCheckedChange={(c) =>
                setSelectedDlqIds((prev) =>
                  c ? Array.from(new Set([...prev, row.id])) : prev.filter((id) => id !== row.id),
                )
              }
            />
          </div>
        ) : null,
    },
    {
      key: 'source',
      title: '死信来源 / Stream',
      render: (row) => (
        <div>
          <div className="flex items-center gap-1.5">
            <Badge tone="neutral" className="h-5 font-mono text-[10px]">
              {row.sourceType}
            </Badge>
            <span className="font-mono text-xs text-foreground">{row.businessType || row.streamKey || '-'}</span>
          </div>
          <div className="mt-0.5 line-clamp-1 text-[11px] text-destructive">{row.lastError || '-'}</div>
        </div>
      ),
    },
    {
      key: 'retry',
      title: '重试 / 状态',
      width: 120,
      render: (row) => (
        <div className="flex items-center gap-1.5 text-xs">
          <span className="font-mono">{row.retryCount}次</span>
          <Badge tone="neutral"
            className={
              row.status === 'REPLAYED'
                ? 'h-5 bg-emerald-500/12 text-[10px] text-emerald-700'
                : row.status === 'IGNORED'
                  ? 'h-5 text-[10px]'
                  : 'h-5 bg-red-500/12 text-[10px] text-red-700'
            }
          >
            {row.status}
          </Badge>
        </div>
      ),
    },
    {
      key: 'actions',
      title: '操作',
      width: 210,
      align: 'right',
      render: (row) => (
        <div className="flex items-center justify-end gap-1" onClick={(e) => e.stopPropagation()}>
          <Button type="button" variant="ghost" size="sm" className="h-7 px-2 text-xs" onClick={() => setInspectDlq(row)}>
            <IconCode className="mr-1 size-3.5" />
            载荷
          </Button>
          {canReplayDlq && row.status !== 'REPLAYED' ? (
            <>
              <Button
                type="button"
                variant="outline"
                size="sm"
                className="h-7 px-2 text-xs text-primary"
                onClick={() => setDlqConfirm({ mode: 'REPLAY', item: row })}
              >
                <IconRefresh className="mr-1 size-3.5" />
                重放
              </Button>
              <Button
                type="button"
                variant="ghost"
                size="icon"
                className="size-7 text-muted-foreground hover:text-destructive"
                title="忽略"
                onClick={() => setDlqConfirm({ mode: 'IGNORE', item: row })}
              >
                <IconX className="size-3.5" />
              </Button>
            </>
          ) : null}
        </div>
      ),
    },
  ];

  return (
    <>
      <Tabs defaultValue="alerts" className="space-y-4">
        <TabsList variant="tray">
          <TabsTrigger value="alerts" className="text-xs">
            超时与异常告警 ({alertsQuery.data?.total ?? 0})
          </TabsTrigger>
          <TabsTrigger value="dlq" className="text-xs">
            回调与外调死信队列 ({dlqQuery.data?.total ?? 0})
          </TabsTrigger>
          <TabsTrigger value="sla" className="text-xs">
            多级 SLA 升级链配置
          </TabsTrigger>
        </TabsList>

        <TabsContent value="alerts" className="space-y-3">
          <div className="flex items-center justify-between gap-2">
            <Select value={resolvedFilter} onValueChange={(v) => { setResolvedFilter(v); setAlertPage(1); }}>
              <SelectTrigger className="h-8 w-36 text-xs">
                <SelectValue />
              </SelectTrigger>
              <SelectContent>
                <SelectItem value="0">未解决告警</SelectItem>
                <SelectItem value="1">已处置解决</SelectItem>
                <SelectItem value="ALL">全部告警</SelectItem>
              </SelectContent>
            </Select>
          </div>

          <GroupedTable
            columns={alertCols}
            groups={alertGroups}
            rowKey={(r) => String(r.alertId)}
            onRowClick={(r) => setSelectedAlert(r)}
            emptyTitle="暂无活跃告警"
            emptyDescription="系统运行健康，所有流程节点与业务回调均处于正常区间"
          />

          {(alertsQuery.data?.total ?? 0) > 20 ? (
            <div className="flex justify-end">
              <Pagination pageNum={alertPage} pageSize={20} total={alertsQuery.data?.total ?? 0} onPageChange={setAlertPage} />
            </div>
          ) : null}
        </TabsContent>

        <TabsContent value="dlq" className="space-y-3">
          {canReplayDlq && selectedDlqIds.length > 0 ? (
            <div className="flex justify-end">
              <Button
                type="button"
                size="sm"
                onClick={() => setDlqConfirm({ mode: 'BATCH_REPLAY' })}
              >
                <IconRefresh className="mr-1.5 size-3.5" />
                批量重放 ({selectedDlqIds.length})
              </Button>
            </div>
          ) : null}

          <CrmTable
            columns={dlqCols}
            data={dlqQuery.data?.items ?? []}
            loading={dlqQuery.isLoading}
            rowKey={(r) => String(r.id)}
            onRowClick={(r) => setInspectDlq(r)}
            emptyState={<div className="py-8 text-center text-xs text-muted-foreground">死信队列为空</div>}
          />

          {(dlqQuery.data?.total ?? 0) > 20 ? (
            <div className="flex justify-end">
              <Pagination pageNum={dlqPage} pageSize={20} total={dlqQuery.data?.total ?? 0} onPageChange={setDlqPage} />
            </div>
          ) : null}
        </TabsContent>

        <TabsContent value="sla" className="space-y-3">
          <div className="flex items-center justify-between">
            <span className="text-xs text-muted-foreground">
              按业务域配置 L1 / L2 / L3 三级超时分钟数、动作类型与启停开关
            </span>
            {canManageSla ? (
              <Button type="button" size="sm" disabled={saveSlaMut.isPending} onClick={() => saveSlaMut.mutate()}>
                <IconDeviceFloppy className="mr-1.5 size-3.5" />
                保存升级规则
              </Button>
            ) : null}
          </div>

          <div className="grid gap-2.5 sm:grid-cols-2 lg:grid-cols-3">
            {slaDraft.map((rule, idx) => (
              <div key={`${rule.businessModule}_${rule.levelNo}_${idx}`} className="space-y-2 rounded-[10px] border border-border bg-card p-3">
                <div className="flex items-center justify-between">
                  <div className="flex items-center gap-1.5">
                    <Badge tone="neutral" className="font-mono text-[10px]">{rule.businessModule}</Badge>
                    <Badge tone="neutral" className="h-5 text-[10px]">L{rule.levelNo} 升级</Badge>
                  </div>
                  <Switch
                    checked={rule.enabled}
                    disabled={!canManageSla}
                    onCheckedChange={(c) =>
                      setSlaDraft((prev) => prev.map((r, i) => (i === idx ? { ...r, enabled: c } : r)))
                    }
                  />
                </div>
                <div className="grid grid-cols-2 gap-2">
                  <div className="space-y-0.5">
                    <label className="text-[11px] text-muted-foreground">超时阈值（分钟）</label>
                    <Input
                      type="number"
                      min={5}
                      disabled={!canManageSla}
                      value={rule.timeoutMinutes}
                      onChange={(e) =>
                        setSlaDraft((prev) =>
                          prev.map((r, i) => (i === idx ? { ...r, timeoutMinutes: Number(e.target.value) || 60 } : r)),
                        )
                      }
                      className="h-7 font-mono text-xs"
                    />
                  </div>
                  <div className="space-y-0.5">
                    <label className="text-[11px] text-muted-foreground">升级动作</label>
                    <Select
                      value={rule.actionType}
                      disabled={!canManageSla}
                      onValueChange={(v) =>
                        setSlaDraft((prev) => prev.map((r, i) => (i === idx ? { ...r, actionType: v } : r)))
                      }
                    >
                      <SelectTrigger className="h-7 text-xs">
                        <SelectValue />
                      </SelectTrigger>
                      <SelectContent>
                        <SelectItem value="NOTIFY">提醒本人</SelectItem>
                        <SelectItem value="ESCALATE_LEADER">升级直属上级</SelectItem>
                        <SelectItem value="REASSIGN_ROLE">改派兜底角色</SelectItem>
                      </SelectContent>
                    </Select>
                  </div>
                </div>
              </div>
            ))}
          </div>
        </TabsContent>
      </Tabs>

      {/* 告警根因诊断树抽屉 */}
      <Sheet open={Boolean(selectedAlert)} onOpenChange={(o) => !o && setSelectedAlert(null)}>
        <SheetContent side="right" className="flex w-full max-w-[640px] flex-col gap-0 p-0 sm:max-w-[640px]">
          <SheetHeader className="border-b border-border px-6 py-4">
            <SheetTitle className="text-base">故障根因诊断与处置</SheetTitle>
            <SheetDescription className="text-xs">{selectedAlert?.summary}</SheetDescription>
          </SheetHeader>
          <div className="flex-1 space-y-4 overflow-y-auto p-6">
            <RootCauseTree
              root={selectedAlert?.rootCauseTree}
              onAction={() => {
                if (selectedAlert?.instanceId) {
                  setSelectedAlert(null);
                  onOpenInstance(selectedAlert.instanceId);
                }
              }}
            />

            {canHandleAlert && selectedAlert && selectedAlert.resolvedFlag === 0 ? (
              <div className="flex flex-wrap items-center gap-2 border-t border-border pt-4">
                <Button
                  type="button"
                  variant="outline"
                  size="sm"
                  disabled={handleAlertMut.isPending}
                  onClick={() => handleAlertMut.mutate({ alertId: selectedAlert.alertId, action: 'URGE' })}
                >
                  <IconBellRinging className="mr-1.5 size-3.5" />
                  立即催办
                </Button>
                <Button
                  type="button"
                  variant="outline"
                  size="sm"
                  disabled={handleAlertMut.isPending}
                  onClick={() => handleAlertMut.mutate({ alertId: selectedAlert.alertId, action: 'ESCALATE' })}
                >
                  强制升级
                </Button>
                <Button
                  type="button"
                  size="sm"
                  disabled={handleAlertMut.isPending}
                  onClick={() =>
                    handleAlertMut.mutate({
                      alertId: selectedAlert.alertId,
                      action: 'MANUAL_CLOSE',
                      note: '运维人员已核实并标记解决',
                    })
                  }
                >
                  <IconCheck className="mr-1.5 size-3.5" />
                  标记已解决
                </Button>
              </div>
            ) : null}
          </div>
        </SheetContent>
      </Sheet>

      {/* 死信载荷详情抽屉 */}
      <Sheet open={Boolean(inspectDlq)} onOpenChange={(o) => !o && setInspectDlq(null)}>
        <SheetContent side="right" className="flex w-full max-w-[640px] flex-col gap-0 p-0 sm:max-w-[640px]">
          <SheetHeader className="border-b border-border px-6 py-4">
            <SheetTitle className="text-base">死信记录载荷详情 #{inspectDlq?.id}</SheetTitle>
            <SheetDescription className="text-xs">
              {inspectDlq?.sourceType} · {inspectDlq?.streamKey || inspectDlq?.businessType}
            </SheetDescription>
          </SheetHeader>
          <div className="flex-1 space-y-4 overflow-y-auto p-6">
            <div className="rounded-[10px] border border-red-500/30 bg-red-500/5 p-3 text-xs text-red-700 dark:text-red-300">
              {inspectDlq?.lastError || '无错误详情'}
            </div>
            <CodeBlockClean
              title="原始投递载荷 (JSON)"
              language="json"
              code={inspectDlq?.payloadJson || '{}'}
              maxHeight={420}
            />
          </div>
        </SheetContent>
      </Sheet>

      <ConfirmAlertDialog
        open={Boolean(dlqConfirm)}
        onOpenChange={(o) => !o && setDlqConfirm(null)}
        title={
          dlqConfirm?.mode === 'IGNORE'
            ? '确认忽略死信记录'
            : dlqConfirm?.mode === 'BATCH_REPLAY'
              ? `批量重放 ${selectedDlqIds.length} 条死信`
              : `重放死信记录 #${dlqConfirm?.item?.id ?? ''}`
        }
        description="所有死信重放与忽略操作均受幂等保护并写入不可变审计日志。"
        requireReason={dlqConfirm?.mode === 'IGNORE'}
        destructive={dlqConfirm?.mode === 'IGNORE'}
        loading={replayMut.isPending}
        onConfirm={(reason) => replayMut.mutate(reason)}
      />
    </>
  );
}
