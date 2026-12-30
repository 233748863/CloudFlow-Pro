import * as React from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { IconEdit, IconPlus, IconRefresh } from '@tabler/icons-react';
import { PageHeader } from '@/components/patterns/page-header/PageHeader';
import { DataTablePro, type DataTableColumn } from '@/components/patterns/data-table/DataTablePro';
import { PlatformAccessGate, usePlatformAccess } from '@/components/patterns/platform-access/PlatformAccessGate';
import { Dialog, DialogContent, DialogFooter, DialogHeader, DialogTitle } from '@/components/ui/dialog';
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
    description: '',
    status: '0',
    menuIdsText: '',
  });

  const platformAccess = usePlatformAccess();

  const query = useQuery({
    queryKey: ['tenant', 'packages', pageNum, pageSize, keyword],
    queryFn: () => getTenantPackagePage({ pageNum, pageSize, keyword: keyword.trim() || undefined }),
    enabled: platformAccess.isVerified,
  });

  const rows = query.data?.items ?? query.data?.records ?? [];

  const saveMutation = useMutation({
    mutationFn: () => {
      const menuIds = form.menuIdsText
        .split(',')
        .map((s) => Number(s.trim()))
        .filter((n) => Number.isFinite(n) && n > 0);
      return saveTenantPackage(
        {
          packageId: editing?.packageId,
          packageCode: form.packageCode.trim(),
          packageName: form.packageName.trim(),
          description: form.description.trim() || undefined,
          status: form.status,
          menuIds,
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
    { key: 'status', title: '状态', width: 85, render: (row) => <Badge tone={row.status === '0' ? 'success' : 'neutral'}>{row.status === '0' ? '启用' : '停用'}</Badge> },
    { key: 'description', title: '说明', render: (row) => <span className="text-muted-foreground">{row.description || '-'}</span> },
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
              description: row.description || '',
              status: row.status || '0',
              menuIdsText: (row.menuIds ?? []).join(','),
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
                  setForm({ packageCode: '', packageName: '', description: '', status: '0', menuIdsText: '' });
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
        <div className="flex min-h-0 flex-1 flex-col p-4">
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
            <div className="space-y-1">
              <label className="text-xs font-medium text-muted-foreground">描述</label>
              <Input value={form.description} onChange={(e) => setForm((p) => ({ ...p, description: e.target.value }))} />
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
