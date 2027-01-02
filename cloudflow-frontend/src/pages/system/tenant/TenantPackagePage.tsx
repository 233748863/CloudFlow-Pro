import * as React from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { IconEdit, IconPlus, IconRefresh } from '@tabler/icons-react';
import { PageHeader } from '@/components/patterns/page-header/PageHeader';
import { DataTablePro, type DataTableColumn } from '@/components/patterns/data-table/DataTablePro';
import { PlatformAccessGate, usePlatformAccess } from '@/components/patterns/platform-access/PlatformAccessGate';
import { Dialog, DialogContent, DialogFooter, DialogHeader, DialogTitle } from '@/components/ui/dialog';
import { KpiBoard } from '@/components/ui/kpi-board';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Badge } from '@/components/ui/badge';
import { toast } from '@/components/ui/toast';
import {
  getTenantPackagePage,
  saveTenantPackage,
  type TenantPackageTemplateVO,
} from '@/services/system/tenant';
import { getErrorMessage } from '@/utils/errorMessage';

export default function TenantPackagePage() {
  const queryClient = useQueryClient();
  const [pageNum, setPageNum] = React.useState(1);
  const [pageSize, setPageSize] = React.useState(20);
  const [keyword, setKeyword] = React.useState('');
  const [dialogOpen, setDialogOpen] = React.useState(false);
  const [editing, setEditing] = React.useState<TenantPackageTemplateVO | null>(null);
  const [form, setForm] = React.useState({
    packageCode: '',
    packageName: '',
    remark: '',
    status: '0',
    menuIdsText: '',
    maxUsers: '100',
    maxStorageMb: '10240',
    price: '0',
    billingCycle: 'YEARLY',
    sortNo: '10',
  });

  const platformAccess = usePlatformAccess();

  const query = useQuery({
    queryKey: ['tenant', 'packages', pageNum, pageSize, keyword],
    queryFn: () => getTenantPackagePage({ pageNum, pageSize, keyword: keyword.trim() || undefined }),
    enabled: platformAccess.isVerified,
  });

  const rawRows = query.data?.rows ?? query.data?.items ?? query.data?.records ?? [];
  const rows = React.useMemo(() => {
    const kw = keyword.trim().toLowerCase();
    if (!kw) return rawRows;
    return rawRows.filter(
      (row) =>
        row.packageCode.toLowerCase().includes(kw) ||
        row.packageName.toLowerCase().includes(kw) ||
        (row.remark || row.description || '').toLowerCase().includes(kw),
    );
  }, [rawRows, keyword]);
  const enabledPackageCount = React.useMemo(
    () => rows.filter((row) => row.status === '0').length,
    [rows],
  );
  const avgMenuCount = React.useMemo(() => {
    if (rows.length === 0) return 0;
    const sum = rows.reduce((acc, row) => acc + (row.menuIds?.length ?? 0), 0);
    return Math.round(sum / rows.length);
  }, [rows]);

  const saveMutation = useMutation({
    mutationFn: () => {
      const menuIds = form.menuIdsText
        .split(',')
        .map((s) => Number(s.trim()))
        .filter((n) => Number.isFinite(n) && n > 0);
      return saveTenantPackage(
        {
          packageId: editing?.packageId,
          version: editing?.version,
          packageCode: form.packageCode.trim(),
          packageName: form.packageName.trim(),
          remark: form.remark.trim() || undefined,
          status: form.status || '0',
          menuIds,
          enabledModules: editing?.enabledModules && editing.enabledModules.length > 0
            ? editing.enabledModules
            : ['WORKFLOW', 'OA', 'CRM', 'HR'],
          maxUsers: Math.max(1, Number(form.maxUsers) || 100),
          maxStorageMb: Math.max(100, Number(form.maxStorageMb) || 10240),
          price: Math.max(0, Number(form.price) || 0),
          billingCycle: form.billingCycle || 'YEARLY',
          sortNo: Math.max(0, Number(form.sortNo) || 0),
        },
        Boolean(editing),
      );
    },
    onSuccess: async () => {
      toast.success(editing ? '套餐已更新' : '套餐已创建');
      setDialogOpen(false);
      await queryClient.invalidateQueries({ queryKey: ['tenant', 'packages'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '保存套餐失败')),
  });

  const columns: DataTableColumn<TenantPackageTemplateVO>[] = [
    { key: 'packageCode', title: '套餐编码', render: (row) => <span className="font-mono text-xs">{row.packageCode}</span> },
    { key: 'packageName', title: '套餐名称', render: (row) => <span className="font-medium">{row.packageName}</span> },
    { key: 'version', title: '版本', width: 70, render: (row) => <Badge tone="purple">v{row.version}</Badge> },
    { key: 'menuCount', title: '包含菜单数', width: 100, render: (row) => <span className="tabular-nums">{row.menuIds?.length ?? 0}</span> },
    {
      key: 'quota',
      title: '配额上限',
      width: 170,
      render: (row) => {
        const storageMb = row.maxStorageMb ?? 0;
        const storageText = storageMb >= 1024 ? `${(storageMb / 1024).toFixed(storageMb % 1024 === 0 ? 0 : 1)} GB` : `${storageMb} MB`;
        return <span className="tabular-nums text-xs text-muted-foreground">{row.maxUsers ?? '-'} 人 / {storageText}</span>;
      },
    },
    { key: 'status', title: '状态', width: 85, render: (row) => <Badge tone={row.status === '0' ? 'success' : 'neutral'}>{row.status === '0' ? '启用' : '停用'}</Badge> },
    { key: 'remark', title: '说明', render: (row) => <span className="text-muted-foreground">{row.remark || row.description || '-'}</span> },
    {
      key: 'actions',
      title: '操作',
      width: 80,
      align: 'right',
      render: (row) => (
        <Button
          size="icon-xs"
          variant="ghost"
          onClick={() => {
            setEditing(row);
            setForm({
              packageCode: row.packageCode,
              packageName: row.packageName,
              remark: row.remark || row.description || '',
              status: row.status || '0',
              menuIdsText: (row.menuIds ?? []).join(','),
              maxUsers: String(row.maxUsers ?? 100),
              maxStorageMb: String(row.maxStorageMb ?? 10240),
              price: String(row.price ?? 0),
              billingCycle: row.billingCycle || 'YEARLY',
              sortNo: String(row.sortNo ?? 10),
            });
            setDialogOpen(true);
          }}
        >
          <IconEdit className="size-3.5" />
        </Button>
      ),
    },
  ];

  return (
    <div className="flex min-h-0 flex-1 flex-col">
      <PageHeader
        title="租户套餐模板"
        subtitle="定义不同版本订阅方案的功能菜单边界，支持按租户快速复用与版本升级"
        actions={
          platformAccess.isVerified ? (
            <>
              <Button size="sm" variant="outline" onClick={() => void query.refetch()}>
                <IconRefresh className="size-3.5" />
                刷新
              </Button>
              <Button
                size="sm"
                onClick={() => {
                  setEditing(null);
                  setForm({
                    packageCode: '',
                    packageName: '',
                    remark: '',
                    status: '0',
                    menuIdsText: '',
                    maxUsers: '100',
                    maxStorageMb: '10240',
                    price: '0',
                    billingCycle: 'YEARLY',
                    sortNo: '10',
                  });
                  setDialogOpen(true);
                }}
              >
                <IconPlus className="size-3.5" />
                新建套餐
              </Button>
            </>
          ) : undefined
        }
        filterBar={
          platformAccess.isVerified ? (
            <Input
              value={keyword}
              onChange={(e) => { setKeyword(e.target.value); setPageNum(1); }}
              placeholder="搜索套餐名称或编码…"
              className="w-64"
            />
          ) : undefined
        }
      />

      <PlatformAccessGate
        title="租户套餐模板"
        state={platformAccess.state}
        loading={platformAccess.isLoading}
        error={platformAccess.error}
        onVerified={() => void queryClient.invalidateQueries({ queryKey: ['tenant', 'packages'] })}
      >
        <div className="flex min-h-0 flex-1 flex-col gap-3 p-4">
          <KpiBoard
            items={[
              { id: 'total', label: '套餐模板总数', value: query.data?.total ?? rows.length, tone: 'info' },
              { id: 'enabled', label: '启用中套餐', value: enabledPackageCount, tone: 'success' },
              { id: 'disabled', label: '已停用套餐', value: Math.max(0, rows.length - enabledPackageCount), tone: 'default' },
              { id: 'avgMenus', label: '平均授权菜单数', value: avgMenuCount, tone: 'warning' },
            ]}
          />
          <DataTablePro
            className="min-h-0 flex-1"
            columns={columns}
            data={rows}
            rowKey={(row) => row.packageId}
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
        <DialogContent>
          <DialogHeader><DialogTitle>{editing ? '编辑租户套餐' : '新建租户套餐'}</DialogTitle></DialogHeader>
          <div className="space-y-3 py-2">
            <div className="space-y-1">
              <label className="text-xs font-medium text-muted-foreground">套餐编码</label>
              <Input value={form.packageCode} disabled={Boolean(editing)} onChange={(e) => setForm((p) => ({ ...p, packageCode: e.target.value }))} />
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-muted-foreground">套餐名称</label>
              <Input value={form.packageName} onChange={(e) => setForm((p) => ({ ...p, packageName: e.target.value }))} />
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-muted-foreground">授权菜单 ID 列表（逗号分隔）</label>
              <Input value={form.menuIdsText} onChange={(e) => setForm((p) => ({ ...p, menuIdsText: e.target.value }))} placeholder="1,100,101" />
            </div>
            <div className="grid grid-cols-2 gap-3">
              <div className="space-y-1">
                <label className="text-xs font-medium text-muted-foreground">用户数上限</label>
                <Input type="number" min={1} value={form.maxUsers} onChange={(e) => setForm((p) => ({ ...p, maxUsers: e.target.value }))} />
              </div>
              <div className="space-y-1">
                <label className="text-xs font-medium text-muted-foreground">存储上限（MB）</label>
                <Input type="number" min={100} value={form.maxStorageMb} onChange={(e) => setForm((p) => ({ ...p, maxStorageMb: e.target.value }))} />
              </div>
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-muted-foreground">描述</label>
              <Input value={form.remark} onChange={(e) => setForm((p) => ({ ...p, remark: e.target.value }))} />
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" onClick={() => setDialogOpen(false)}>取消</Button>
            <Button disabled={saveMutation.isPending} onClick={() => saveMutation.mutate()}>保存</Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>
    </div>
  );
}
