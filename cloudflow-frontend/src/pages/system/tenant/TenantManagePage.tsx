import * as React from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { IconEdit, IconPlus, IconRefresh, IconTrash } from '@tabler/icons-react';
import { PageHeader } from '@/components/patterns/page-header/PageHeader';
import { DataTablePro, type DataTableColumn } from '@/components/patterns/data-table/DataTablePro';
import { PlatformAccessGate, usePlatformAccess } from '@/components/patterns/platform-access/PlatformAccessGate';
import { ConfirmAlertDialog } from '@/components/ui/confirm-alert';
import { Dialog, DialogContent, DialogFooter, DialogHeader, DialogTitle } from '@/components/ui/dialog';
import { KpiBoard } from '@/components/ui/kpi-board';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Badge } from '@/components/ui/badge';
import { toast } from '@/components/ui/toast';
import {
  createTenant,
  deleteTenant,
  getTenantPage,
  updateTenant,
  type SysTenantVO,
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

  const saveMutation = useMutation({
    mutationFn: async () => {
      if (editing) {
        await updateTenant({ ...form, tenantId: editing.tenantId, version: editing.version });
      } else {
        await createTenant(form);
      }
    },
    onSuccess: async () => {
      toast.success(editing ? '租户已更新' : '租户已创建');
      setDialogOpen(false);
      await queryClient.invalidateQueries({ queryKey: ['tenant', 'list'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '保存租户失败')),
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
          <div className="font-mono text-xs text-muted-foreground">{row.tenantCode}</div>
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
      width: 100,
      align: 'right',
      render: (row) => (
        <div className="flex items-center justify-end gap-1">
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
        subtitle="统筹多租户企业空间、订阅套餐配额、活跃用户数与对象存储用量治理"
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
