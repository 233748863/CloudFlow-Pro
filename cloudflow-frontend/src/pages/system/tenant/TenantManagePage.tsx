import * as React from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  IconChartBar,
  IconEdit,
  IconFlag,
  IconPlus,
  IconRefresh,
  IconRocket,
  IconTrash,
} from '@tabler/icons-react';
import { PageHeader } from '@/components/patterns/page-header/PageHeader';
import { DataTablePro, type DataTableColumn } from '@/components/patterns/data-table/DataTablePro';
import { PlatformAccessGate, usePlatformAccess } from '@/components/patterns/platform-access/PlatformAccessGate';
import { ConfirmAlertDialog } from '@/components/ui/confirm-alert';
import { Dialog, DialogContent, DialogDescription, DialogFooter, DialogHeader, DialogTitle } from '@/components/ui/dialog';
import { KpiBoard } from '@/components/ui/kpi-board';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Badge } from '@/components/ui/badge';
import { toast } from '@/components/ui/toast';
import {
  createTenant,
  deleteTenant,
  getTenantPage,
  getTenantUsageOverview,
  listFeatureFlags,
  provisionTenant,
  refreshTenantUsage,
  removeFeatureFlagOverride,
  saveFeatureFlag,
  setFeatureFlagOverride,
  updateTenant,
  type FeatureFlagVO,
  type SysTenantVO,
  type TenantProvisionResultVO,
} from '@/services/system/tenant';
import { getErrorMessage } from '@/utils/errorMessage';

function formatStorageMb(mb?: number) {
  if (!mb || mb <= 0) return '0 MB';
  if (mb >= 1024 * 1024) return `${(mb / (1024 * 1024)).toFixed(1)} TB`;
  if (mb >= 1024) return `${(mb / 1024).toFixed(1)} GB`;
  return `${mb} MB`;
}

export default function TenantManagePage() {
  const queryClient = useQueryClient();
  const [pageNum, setPageNum] = React.useState(1);
  const [pageSize, setPageSize] = React.useState(20);
  const [keyword, setKeyword] = React.useState('');
  const [dialogOpen, setDialogOpen] = React.useState(false);
  const [editing, setEditing] = React.useState<SysTenantVO | null>(null);
  const [deleteTarget, setDeleteTarget] = React.useState<SysTenantVO | null>(null);
  const [provisionResult, setProvisionResult] = React.useState<TenantProvisionResultVO | null>(null);
  const [usageTenant, setUsageTenant] = React.useState<SysTenantVO | null>(null);
  const [flagDialogOpen, setFlagDialogOpen] = React.useState(false);
  const [overrideTargetTenantId, setOverrideTargetTenantId] = React.useState('');
  const [form, setForm] = React.useState({
    tenantCode: '',
    tenantName: '',
    contactName: '',
    contactPhone: '',
    contactEmail: '',
    userLimit: 100,
    status: '0',
  });

  const platformAccess = usePlatformAccess();

  const query = useQuery({
    queryKey: ['tenant', 'list', pageNum, pageSize, keyword],
    queryFn: () => getTenantPage({ pageNum, pageSize, tenantName: keyword.trim() || undefined }),
    enabled: platformAccess.isVerified,
  });

  const usageQuery = useQuery({
    queryKey: ['tenant', 'usage', usageTenant?.tenantId],
    queryFn: () => getTenantUsageOverview(usageTenant?.tenantId, 14),
    enabled: platformAccess.isVerified && Boolean(usageTenant),
  });

  const flagsQuery = useQuery({
    queryKey: ['tenant', 'feature-flags'],
    queryFn: listFeatureFlags,
    enabled: platformAccess.isVerified && flagDialogOpen,
  });

  const saveMutation = useMutation({
    mutationFn: async () => {
      if (editing) {
        await updateTenant({ ...form, tenantId: editing.tenantId, version: editing.version });
        return null;
      }
      return createTenant(form);
    },
    onSuccess: async (created) => {
      toast.success(editing ? '租户已更新' : '租户已创建并完成初始化');
      setDialogOpen(false);
      if (created) {
        setProvisionResult(created);
      }
      await queryClient.invalidateQueries({ queryKey: ['tenant', 'list'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '保存租户失败')),
  });

  const provisionMutation = useMutation({
    mutationFn: (tenantId: number) => provisionTenant(tenantId),
    onSuccess: (res) => {
      setProvisionResult(res);
      toast.success(res.alreadyProvisioned ? '该租户已完成过初始化（幂等校验通过）' : '租户初始化引导已完成');
    },
    onError: (err) => toast.error(getErrorMessage(err, '租户初始化失败')),
  });

  const refreshUsageMutation = useMutation({
    mutationFn: (tenantId: number) => refreshTenantUsage(tenantId),
    onSuccess: async () => {
      toast.success('六维资源用量已重新汇总');
      await queryClient.invalidateQueries({ queryKey: ['tenant', 'usage', usageTenant?.tenantId] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '刷新用量失败')),
  });

  const toggleFlagMutation = useMutation({
    mutationFn: (flag: FeatureFlagVO) =>
      saveFeatureFlag({
        flagKey: flag.flagKey,
        flagName: flag.flagName,
        module: flag.module,
        description: flag.description,
        defaultEnabled: !flag.defaultEnabled,
        rolloutPct: !flag.defaultEnabled ? 100 : 0,
        enabledPackages: flag.enabledPackages ?? [],
        status: flag.status,
      }),
    onSuccess: async () => {
      toast.success('灰度开关已更新并广播至全集群');
      await queryClient.invalidateQueries({ queryKey: ['tenant', 'feature-flags'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '更新灰度开关失败')),
  });

  const overrideFlagMutation = useMutation({
    mutationFn: (args: { flagKey: string; tenantId: number; mode: 'ALLOW' | 'DENY' }) =>
      setFeatureFlagOverride(args.flagKey, args.tenantId, args.mode, '平台总控台手工覆写'),
    onSuccess: async () => {
      toast.success('租户灰度覆写已生效');
      await queryClient.invalidateQueries({ queryKey: ['tenant', 'feature-flags'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '设置租户覆写失败')),
  });

  const removeOverrideMutation = useMutation({
    mutationFn: (args: { flagKey: string; tenantId: number }) =>
      removeFeatureFlagOverride(args.flagKey, args.tenantId),
    onSuccess: async () => {
      toast.success('已移除租户覆写');
      await queryClient.invalidateQueries({ queryKey: ['tenant', 'feature-flags'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '移除租户覆写失败')),
  });

  const deleteMutation = useMutation({
    mutationFn: (tenantId: number) => deleteTenant(tenantId),
    onSuccess: async () => {
      toast.success('租户已删除');
      setDeleteTarget(null);
      await queryClient.invalidateQueries({ queryKey: ['tenant', 'list'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '删除租户失败')),
  });

  const tenantRows = query.data?.items ?? [];
  const activeTenantCount = React.useMemo(
    () => tenantRows.filter((row) => row.status === '0').length,
    [tenantRows],
  );
  const totalActiveUsers = React.useMemo(
    () => tenantRows.reduce((sum, row) => sum + (row.activeUserCount ?? 0), 0),
    [tenantRows],
  );
  const totalStorageUsed = React.useMemo(
    () => tenantRows.reduce((sum, row) => sum + (row.storageUsed ?? 0), 0),
    [tenantRows],
  );

  const columns: DataTableColumn<SysTenantVO>[] = [
    {
      key: 'tenantName',
      title: '租户名称 / 编码',
      render: (row) => (
        <div>
          <div className="font-medium text-foreground">{row.tenantName}</div>
          <div className="font-mono text-xs text-muted-foreground">{row.tenantCode} · ID {row.tenantId}</div>
        </div>
      ),
    },
    { key: 'packageName', title: '订阅套餐', render: (row) => <Badge tone="info">{row.packageName || '默认套餐'}</Badge> },
    {
      key: 'users',
      title: '活跃用户 / 配额',
      render: (row) => (
        <span className="tabular-nums">
          {row.activeUserCount ?? 0} / {row.userLimit ?? '不限'}
        </span>
      ),
    },
    {
      key: 'storage',
      title: '存储用量',
      render: (row) => (
        <span className="tabular-nums text-xs">
          {formatStorageMb(row.storageUsed)} / {row.storageLimit ? formatStorageMb(row.storageLimit) : '不限'}
        </span>
      ),
    },
    {
      key: 'status',
      title: '状态',
      width: 90,
      render: (row) => <Badge tone={row.status === '0' ? 'success' : 'danger'} dot>{row.status === '0' ? '正常' : '停用'}</Badge>,
    },
    {
      key: 'actions',
      title: '操作',
      width: 210,
      align: 'right',
      render: (row) => (
        <div className="flex items-center justify-end gap-1">
          <Button size="xs" variant="outline" title="查看六维资源用量与配额预警" onClick={() => setUsageTenant(row)}>
            <IconChartBar className="size-3.5" />
            用量
          </Button>
          <Button
            size="xs"
            variant="outline"
            title="一键初始化根部门、管理员与基准字典"
            disabled={provisionMutation.isPending}
            onClick={() => provisionMutation.mutate(row.tenantId)}
          >
            <IconRocket className="size-3.5" />
            初始化
          </Button>
          <Button
            size="icon-xs"
            variant="ghost"
            onClick={() => {
              setEditing(row);
              setForm({
                tenantCode: row.tenantCode,
                tenantName: row.tenantName,
                contactName: row.contactName || '',
                contactPhone: row.contactPhone || '',
                contactEmail: row.contactEmail || '',
                userLimit: row.userLimit ?? 100,
                status: row.status || '0',
              });
              setDialogOpen(true);
            }}
          >
            <IconEdit className="size-3.5" />
          </Button>
          <Button size="icon-xs" variant="ghost" title="删除租户" onClick={() => setDeleteTarget(row)}>
            <IconTrash className="size-3.5 text-destructive" />
          </Button>
        </div>
      ),
    },
  ];

  return (
    <div className="flex min-h-0 flex-1 flex-col">
      <PageHeader
        title="企业租户管理"
        subtitle="统筹多租户企业空间、开户初始化引导、功能灰度开关与六维资源用量计量"
        actions={
          platformAccess.isVerified ? (
            <>
              <Button size="sm" variant="outline" onClick={() => setFlagDialogOpen(true)}>
                <IconFlag className="size-3.5" />
                灰度开关
              </Button>
              <Button size="sm" variant="outline" onClick={() => void query.refetch()}>
                <IconRefresh className="size-3.5" />
                刷新
              </Button>
              <Button
                size="sm"
                onClick={() => {
                  setEditing(null);
                  setForm({ tenantCode: '', tenantName: '', contactName: '', contactPhone: '', contactEmail: '', userLimit: 100, status: '0' });
                  setDialogOpen(true);
                }}
              >
                <IconPlus className="size-3.5" />
                新建租户
              </Button>
            </>
          ) : undefined
        }
        filterBar={
          platformAccess.isVerified ? (
            <Input
              value={keyword}
              onChange={(e) => { setKeyword(e.target.value); setPageNum(1); }}
              placeholder="搜索租户名称…"
              className="w-64"
            />
          ) : undefined
        }
      />

      <PlatformAccessGate
        title="企业租户管理"
        state={platformAccess.state}
        loading={platformAccess.isLoading}
        error={platformAccess.error}
        onVerified={() => void queryClient.invalidateQueries({ queryKey: ['tenant', 'list'] })}
      >
        <div className="flex min-h-0 flex-1 flex-col gap-3 p-4">
          <KpiBoard
            items={[
              { id: 'total', label: '企业租户总数', value: query.data?.total ?? tenantRows.length, tone: 'info' },
              { id: 'active', label: '当前页正常租户', value: activeTenantCount, tone: 'success' },
              { id: 'users', label: '当前页活跃用户', value: totalActiveUsers, tone: 'default' },
              { id: 'storage', label: '当前页累计存储', value: formatStorageMb(totalStorageUsed), tone: 'warning' },
            ]}
          />
          <DataTablePro
            className="min-h-0 flex-1"
            columns={columns}
            data={tenantRows}
            rowKey={(row) => row.tenantId}
            loading={query.isLoading}
            pageNum={pageNum}
            pageSize={pageSize}
            total={query.data?.total ?? 0}
            onPageChange={setPageNum}
            onPageSizeChange={(size) => { setPageSize(size); setPageNum(1); }}
          />
        </div>
      </PlatformAccessGate>

      <Dialog open={dialogOpen} onOpenChange={setDialogOpen}>
        <DialogContent className="max-w-lg">
          <DialogHeader><DialogTitle>{editing ? '编辑租户' : '新建租户'}</DialogTitle></DialogHeader>
          <div className="grid grid-cols-2 gap-3 py-2">
            <div className="space-y-1">
              <label className="text-xs font-medium text-muted-foreground">租户编码</label>
              <Input value={form.tenantCode} disabled={Boolean(editing)} onChange={(e) => setForm((p) => ({ ...p, tenantCode: e.target.value }))} />
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-muted-foreground">租户名称</label>
              <Input value={form.tenantName} onChange={(e) => setForm((p) => ({ ...p, tenantName: e.target.value }))} />
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-muted-foreground">联系人</label>
              <Input value={form.contactName} onChange={(e) => setForm((p) => ({ ...p, contactName: e.target.value }))} />
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-muted-foreground">用户配额</label>
              <Input type="number" value={form.userLimit} onChange={(e) => setForm((p) => ({ ...p, userLimit: Number(e.target.value) }))} />
            </div>
            <div className="space-y-1 col-span-2">
              <label className="text-xs font-medium text-muted-foreground">联系邮箱</label>
              <Input value={form.contactEmail} onChange={(e) => setForm((p) => ({ ...p, contactEmail: e.target.value }))} />
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" onClick={() => setDialogOpen(false)}>取消</Button>
            <Button disabled={saveMutation.isPending} onClick={() => saveMutation.mutate()}>保存</Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      <Dialog open={Boolean(provisionResult)} onOpenChange={(open) => { if (!open) setProvisionResult(null); }}>
        <DialogContent className="max-w-md">
          <DialogHeader>
            <DialogTitle>企业租户开户初始化结果</DialogTitle>
            <DialogDescription>
              {provisionResult?.alreadyProvisioned ? '该租户基础结构已完整就绪，未重复创建数据。' : '已自动创建根部门、企业管理员角色与初始账号，首次登录须强制改密。'}
            </DialogDescription>
          </DialogHeader>
          {provisionResult && (
            <div className="space-y-2 py-2 text-xs">
              <div className="grid grid-cols-2 gap-2 rounded-md border border-border bg-muted/40 p-3">
                <div>租户编码：<span className="font-mono font-medium">{provisionResult.tenantCode}</span></div>
                <div>根部门 ID：<span className="font-mono">{provisionResult.rootDeptId ?? '-'}</span></div>
                <div>管理员账号：<span className="font-mono font-medium">{provisionResult.adminUsername ?? 'admin'}</span></div>
                <div>已授权菜单数：<span className="font-mono">{provisionResult.menusBoundCount}</span></div>
                <div>克隆字典类型：<span className="font-mono">{provisionResult.dictTypesCloned}</span></div>
                <div>克隆字典明细：<span className="font-mono">{provisionResult.dictDataCloned}</span></div>
              </div>
              {provisionResult.initialPasswordOneTime && (
                <div className="rounded-md border border-amber-200 bg-amber-50/70 p-3">
                  <div className="text-amber-800">一次性初始密码（关闭后不再明文展示）</div>
                  <div className="mt-1 font-mono text-sm font-semibold text-amber-950">{provisionResult.initialPasswordOneTime}</div>
                </div>
              )}
            </div>
          )}
          <DialogFooter>
            <Button onClick={() => setProvisionResult(null)}>我已记录</Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      <Dialog open={Boolean(usageTenant)} onOpenChange={(open) => { if (!open) setUsageTenant(null); }}>
        <DialogContent className="max-w-3xl">
          <DialogHeader>
            <DialogTitle>六维资源用量与配额水位 — {usageTenant?.tenantName}</DialogTitle>
            <DialogDescription>统计周期：{usageQuery.data?.periodMonth ?? '当月'}（近 14 天趋势与 80%/95%/100% 超额预警）</DialogDescription>
          </DialogHeader>
          <div className="space-y-3 py-2">
            <div className="grid grid-cols-2 gap-2.5 sm:grid-cols-3">
              {(usageQuery.data?.metrics ?? []).map((m) => (
                <div key={m.metricCode} className="rounded-md border border-border bg-card p-3">
                  <div className="flex items-center justify-between gap-2">
                    <span className="text-xs font-medium text-muted-foreground">{m.metricName}</span>
                    <Badge tone={m.alertState === 'EXCEEDED' || m.alertState === 'CRITICAL' ? 'danger' : m.alertState === 'WARNING' ? 'warning' : 'success'}>
                      {m.utilizationPct}%
                    </Badge>
                  </div>
                  <div className="mt-1.5 text-lg font-semibold tabular-nums">
                    {m.usageValue.toLocaleString()} <span className="text-xs font-normal text-muted-foreground">/ {m.quotaLimit > 0 ? m.quotaLimit.toLocaleString() : '不限'} {m.unit}</span>
                  </div>
                  <div className="mt-1 text-[11px] text-muted-foreground">超额策略：{m.overagePolicy}</div>
                </div>
              ))}
            </div>
            {(usageQuery.data?.recentAlerts?.length ?? 0) > 0 && (
              <div className="rounded-md border border-amber-200 bg-amber-50/50 p-3">
                <div className="text-xs font-semibold text-amber-900">当月配额告警记录</div>
                <div className="mt-1.5 space-y-1 text-xs text-amber-800">
                  {(usageQuery.data?.recentAlerts ?? []).map((a) => (
                    <div key={a.alertId} className="flex items-center justify-between">
                      <span>{a.metricCode} 触及 {a.thresholdLevel}% 阈值（{a.usageValue}/{a.quotaLimit}）</span>
                      <span className="font-mono text-[11px]">{a.actionTaken}</span>
                    </div>
                  ))}
                </div>
              </div>
            )}
          </div>
          <DialogFooter>
            <Button
              variant="outline"
              disabled={!usageTenant || refreshUsageMutation.isPending}
              onClick={() => usageTenant && refreshUsageMutation.mutate(usageTenant.tenantId)}
            >
              <IconRefresh className="size-3.5" />
              立即重算用量
            </Button>
            <Button onClick={() => setUsageTenant(null)}>关闭</Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      <Dialog open={flagDialogOpen} onOpenChange={setFlagDialogOpen}>
        <DialogContent className="max-w-4xl">
          <DialogHeader>
            <DialogTitle>平台功能灰度开关（Feature Flags）</DialogTitle>
            <DialogDescription>四级确定性评估：租户显式覆写（DENY/ALLOW）&gt; 套餐名单 &gt; CRC32 百分比灰度 &gt; 全局默认，修改秒级广播全集群。</DialogDescription>
          </DialogHeader>
          <div className="flex items-center gap-2 pb-1">
            <Input
              className="w-56"
              placeholder="输入目标租户ID用于快速覆写…"
              value={overrideTargetTenantId}
              onChange={(e) => setOverrideTargetTenantId(e.target.value)}
            />
            <span className="text-xs text-muted-foreground">填入租户 ID 后可对任意开关执行单独放行或强制关闭</span>
          </div>
          <div className="max-h-[420px] space-y-2 overflow-y-auto pr-1">
            {(flagsQuery.data ?? []).map((flag) => (
              <div key={flag.flagKey} className="rounded-md border border-border bg-card p-3">
                <div className="flex flex-wrap items-center justify-between gap-2">
                  <div>
                    <div className="flex items-center gap-2">
                      <span className="font-medium text-sm">{flag.flagName}</span>
                      <Badge tone="info">{flag.module}</Badge>
                      <span className="font-mono text-xs text-muted-foreground">{flag.flagKey}</span>
                    </div>
                    <div className="mt-0.5 text-xs text-muted-foreground">{flag.description}</div>
                  </div>
                  <div className="flex items-center gap-1.5">
                    <Badge tone={flag.defaultEnabled ? 'success' : 'neutral'}>
                      全局：{flag.defaultEnabled ? '开启' : '关闭'} ({flag.rolloutPct}%)
                    </Badge>
                    <Button
                      size="xs"
                      variant="outline"
                      disabled={toggleFlagMutation.isPending}
                      onClick={() => toggleFlagMutation.mutate(flag)}
                    >
                      {flag.defaultEnabled ? '切为关闭' : '切为开启'}
                    </Button>
                    {Number(overrideTargetTenantId) > 0 && (
                      <>
                        <Button
                          size="xs"
                          variant="outline"
                          onClick={() => overrideFlagMutation.mutate({ flagKey: flag.flagKey, tenantId: Number(overrideTargetTenantId), mode: 'ALLOW' })}
                        >
                          单租户放行
                        </Button>
                        <Button
                          size="xs"
                          variant="outline"
                          onClick={() => overrideFlagMutation.mutate({ flagKey: flag.flagKey, tenantId: Number(overrideTargetTenantId), mode: 'DENY' })}
                        >
                          单租户禁用
                        </Button>
                      </>
                    )}
                  </div>
                </div>
                {(flag.overrides?.length ?? 0) > 0 && (
                  <div className="mt-2 flex flex-wrap gap-1.5">
                    {flag.overrides.map((ov) => (
                      <Badge key={ov.id} tone={ov.overrideMode === 'ALLOW' ? 'success' : 'danger'}>
                        租户 {ov.targetTenantId}: {ov.overrideMode}
                        <button
                          type="button"
                          className="ml-1 underline"
                          onClick={() => removeOverrideMutation.mutate({ flagKey: flag.flagKey, tenantId: ov.targetTenantId })}
                        >
                          移除
                        </button>
                      </Badge>
                    ))}
                  </div>
                )}
              </div>
            ))}
          </div>
          <DialogFooter>
            <Button onClick={() => setFlagDialogOpen(false)}>关闭</Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      <ConfirmAlertDialog
        open={Boolean(deleteTarget)}
        onOpenChange={(open) => { if (!open) setDeleteTarget(null); }}
        title="删除企业租户"
        description={`确定删除租户「${deleteTarget?.tenantName ?? ''}（${deleteTarget?.tenantCode ?? ''}）」吗？此操作将影响该租户下所有账号登录。`}
        destructive
        confirmLabel="确认删除"
        loading={deleteMutation.isPending}
        onConfirm={() => {
          if (deleteTarget) deleteMutation.mutate(deleteTarget.tenantId);
        }}
      />
    </div>
  );
}
