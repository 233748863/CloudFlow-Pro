import * as React from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { IconEdit, IconPlus, IconRefresh, IconTrash } from '@tabler/icons-react';
import { PageHeader } from '@/components/patterns/page-header/PageHeader';
import { DataTablePro, type DataTableColumn } from '@/components/patterns/data-table/DataTablePro';
import { PlatformAccessGate, usePlatformAccess } from '@/components/patterns/platform-access/PlatformAccessGate';
import { Dialog, DialogContent, DialogFooter, DialogHeader, DialogTitle } from '@/components/ui/dialog';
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

function formatBytes(bytes?: number) {
  if (!bytes || bytes <= 0) return '0 B';
  const units = ['B', 'KB', 'MB', 'GB', 'TB'];
  const i = Math.min(Math.floor(Math.log(bytes) / Math.log(1024)), units.length - 1);
  return `${(bytes / Math.pow(1024, i)).toFixed(1)} ${units[i]}`;
}

export default function TenantManagePage() {
  const queryClient = useQueryClient();
  const [pageNum, setPageNum] = React.useState(1);
  const [pageSize, setPageSize] = React.useState(20);
  const [keyword, setKeyword] = React.useState('');
  const [dialogOpen, setDialogOpen] = React.useState(false);
  const [editing, setEditing] = React.useState<SysTenantVO | null>(null);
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
      await queryClient.invalidateQueries({ queryKey: ['tenant', 'list'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '删除租户失败')),
  });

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
          {formatBytes(row.storageUsed)} / {row.storageLimit ? formatBytes(row.storageLimit) : '不限'}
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
          <Button size="icon-xs" variant="ghost" onClick={() => deleteMutation.mutate(row.tenantId)}>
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
        <div className="flex min-h-0 flex-1 flex-col p-4">
          <DataTablePro
            className="min-h-0 flex-1"
            columns={columns}
            data={query.data?.items ?? []}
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
    </div>
  );
}
