import * as React from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  IconBan,
  IconCheck,
  IconEdit,
  IconPlugConnected,
  IconPlus,
  IconRefresh,
} from '@tabler/icons-react';
import { PageHeader } from '@/components/patterns/page-header/PageHeader';
import { DataTablePro, type DataTableColumn } from '@/components/patterns/data-table/DataTablePro';
import { PlatformAccessGate, usePlatformAccess } from '@/components/patterns/platform-access/PlatformAccessGate';
import { Dialog, DialogContent, DialogDescription, DialogFooter, DialogHeader, DialogTitle } from '@/components/ui/dialog';
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from '@/components/ui/select';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Badge } from '@/components/ui/badge';
import { Card } from '@/components/ui/card';
import { toast } from '@/components/ui/toast';
import {
  disableDataSource,
  getDataSourceOverview,
  registerDataSource,
  saveDataSource,
  testDataSource,
  type DataSourceVO,
} from '@/services/system/tenant';
import { getErrorMessage } from '@/utils/errorMessage';
import { COMMON_STATUS_LABELS, labelOf } from '@/lib/enum-labels';

interface DsFormState {
  configId?: number;
  version?: number;
  configName: string;
  dsKey: string;
  url: string;
  username: string;
  password: string;
  secretAction: 'KEEP' | 'REPLACE' | 'CLEAR';
  maxActive: string;
  targetServicesText: string;
  remark: string;
}

const DEFAULT_DS_FORM: DsFormState = {
  configName: '',
  dsKey: '',
  url: 'jdbc:mysql://127.0.0.1:3306/cloudflow_tenant?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai',
  username: '',
  password: '',
  secretAction: 'REPLACE',
  maxActive: '5',
  targetServicesText: 'cloudflow-auth',
  remark: '',
};

export default function DataSourcePage() {
  const queryClient = useQueryClient();
  const [pageNum, setPageNum] = React.useState(1);
  const [pageSize, setPageSize] = React.useState(20);
  const [keyword, setKeyword] = React.useState('');

  const [dialogOpen, setDialogOpen] = React.useState(false);
  const [isEdit, setIsEdit] = React.useState(false);
  const [form, setForm] = React.useState<DsFormState>(DEFAULT_DS_FORM);

  const [actionTarget, setActionTarget] = React.useState<{ row: DataSourceVO; mode: 'register' | 'disable' } | null>(null);
  const [confirmationText, setConfirmationText] = React.useState('');

  const platformAccess = usePlatformAccess();

  const query = useQuery({
    queryKey: ['tenant', 'data-sources', pageNum, pageSize],
    queryFn: () => getDataSourceOverview({ pageNum, pageSize }),
    enabled: platformAccess.isVerified,
  });

  const allRows = query.data?.page?.items ?? [];
  const rows = React.useMemo(() => {
    const q = keyword.trim().toLowerCase();
    if (!q) return allRows;
    return allRows.filter((r) =>
      `${r.configName || ''} ${r.dsKey || ''} ${r.url || ''}`.toLowerCase().includes(q),
    );
  }, [allRows, keyword]);
  const total = keyword.trim() ? rows.length : (query.data?.page?.total ?? allRows.length);

  const saveMutation = useMutation({
    mutationFn: () => {
      if (!form.configName.trim() || !form.dsKey.trim() || !form.url.trim() || !form.username.trim()) {
        throw new Error('请填写数据源名称、标识、JDBC URL 与用户名');
      }
      const services = form.targetServicesText
        .split(',')
        .map((s) => s.trim())
        .filter(Boolean);
      if (services.length === 0) {
        throw new Error('请至少填写一个目标微服务名');
      }
      return saveDataSource(
        {
          configId: isEdit ? form.configId : undefined,
          version: isEdit ? (form.version ?? 0) : undefined,
          configName: form.configName.trim(),
          dsKey: form.dsKey.trim(),
          url: form.url.trim(),
          username: form.username.trim(),
          password: form.secretAction === 'REPLACE' ? form.password : undefined,
          secretAction: form.secretAction,
          maxActive: Math.max(1, Math.min(20, Number(form.maxActive) || 5)),
          targetServices: services,
          remark: form.remark.trim() || undefined,
        },
        isEdit,
      );
    },
    onSuccess: async () => {
      toast.success(isEdit ? '数据源配置已更新' : '数据源配置已创建');
      setDialogOpen(false);
      await queryClient.invalidateQueries({ queryKey: ['tenant', 'data-sources'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '保存数据源配置失败')),
  });

  const testMutation = useMutation({
    mutationFn: (row: DataSourceVO) => testDataSource(row.configId, row.version ?? 0),
    onSuccess: async (res) => {
      if (res?.successful === false) {
        toast.error(res.message || '数据源连通性检测未通过');
      } else {
        toast.success(res?.message || `连通性检测通过（耗时 ${res?.elapsedMillis ?? 0}ms）`);
      }
      await queryClient.invalidateQueries({ queryKey: ['tenant', 'data-sources'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '连通性测试失败')),
  });

  const lifecycleMutation = useMutation({
    mutationFn: () => {
      if (!actionTarget) throw new Error('未选择数据源');
      if (!confirmationText.trim()) throw new Error('请输入确认口令（一般为数据源 dsKey）');
      const payload = {
        version: actionTarget.row.version ?? 0,
        confirmation: confirmationText.trim(),
        targetServices: actionTarget.row.targetServices,
      };
      return actionTarget.mode === 'register'
        ? registerDataSource(actionTarget.row.configId, payload)
        : disableDataSource(actionTarget.row.configId, payload);
    },
    onSuccess: async () => {
      toast.success(actionTarget?.mode === 'register' ? '数据源已注册生效' : '数据源已停用');
      setActionTarget(null);
      setConfirmationText('');
      await queryClient.invalidateQueries({ queryKey: ['tenant', 'data-sources'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '执行数据源状态切换失败')),
  });

  const openCreate = () => {
    setIsEdit(false);
    setForm({
      ...DEFAULT_DS_FORM,
      targetServicesText: (query.data?.allowedServices ?? ['cloudflow-auth']).slice(0, 1).join(','),
    });
    setDialogOpen(true);
  };

  const openEdit = (row: DataSourceVO) => {
    setIsEdit(true);
    setForm({
      configId: row.configId,
      version: row.version ?? 0,
      configName: row.configName,
      dsKey: row.dsKey,
      url: row.url,
      username: row.username,
      password: '',
      secretAction: 'KEEP',
      maxActive: String(row.maxActive ?? 5),
      targetServicesText: (row.targetServices ?? []).join(','),
      remark: row.remark || '',
    });
    setDialogOpen(true);
  };

  const columns: DataTableColumn<DataSourceVO>[] = [
    { key: 'dsKey', title: '数据源标识', width: 140, render: (row) => <span className="font-mono text-xs">{row.dsKey}</span> },
    { key: 'configName', title: '名称', width: 150, render: (row) => <span className="font-medium">{row.configName}</span> },
    { key: 'url', title: 'JDBC 连接地址', render: (row) => <span className="block max-w-[260px] truncate font-mono text-xs text-muted-foreground">{row.url}</span> },
    {
      key: 'targetServices',
      title: '目标服务',
      width: 160,
      render: (row) => <span className="text-xs text-muted-foreground">{(row.targetServices ?? []).join(', ') || '-'}</span>,
    },
    {
      key: 'status',
      title: '状态',
      width: 95,
      render: (row) => (
        <Badge tone={row.status === 'REGISTERED' || row.status === 'ACTIVE' ? 'success' : row.status === 'DISABLED' ? 'neutral' : 'info'}>
          {labelOf(row.status, COMMON_STATUS_LABELS, row.status)}
        </Badge>
      ),
    },
    {
      key: 'actions',
      title: '操作',
      width: 240,
      align: 'right',
      render: (row) => (
        <div className="flex items-center justify-end gap-1">
          <Button size="xs" variant="outline" disabled={testMutation.isPending} onClick={() => testMutation.mutate(row)}>
            <IconPlugConnected className="size-3.5" />
            测试
          </Button>
          <Button size="icon-xs" variant="ghost" title="编辑" onClick={() => openEdit(row)}>
            <IconEdit className="size-3.5" />
          </Button>
          {row.status !== 'REGISTERED' ? (
            <Button
              size="xs"
              variant="outline"
              onClick={() => {
                setActionTarget({ row, mode: 'register' });
                setConfirmationText(row.dsKey);
              }}
            >
              <IconCheck className="size-3.5" />
              注册
            </Button>
          ) : (
            <Button
              size="xs"
              variant="outline"
              onClick={() => {
                setActionTarget({ row, mode: 'disable' });
                setConfirmationText(row.dsKey);
              }}
            >
              <IconBan className="size-3.5" />
              停用
            </Button>
          )}
        </div>
      ),
    },
  ];

  return (
    <div className="flex min-h-0 flex-1 flex-col">
      <PageHeader
        title="多数据源管理"
        actions={
          platformAccess.isVerified ? (
            <>
              <Button size="sm" variant="outline" onClick={() => void query.refetch()}>
                <IconRefresh className="size-3.5" />
                刷新
              </Button>
              <Button size="sm" onClick={openCreate}>
                <IconPlus className="size-3.5" />
                新建数据源
              </Button>
            </>
          ) : undefined
        }
        filterBar={
          platformAccess.isVerified ? (
            <Input
              value={keyword}
              onChange={(e) => { setKeyword(e.target.value); setPageNum(1); }}
              placeholder="搜索数据源名称、标识或地址…"
              className="w-72"
            />
          ) : undefined
        }
      />

      <PlatformAccessGate
        title="多数据源管理"
        state={platformAccess.state}
        loading={platformAccess.isLoading}
        error={platformAccess.error}
        onVerified={() => void queryClient.invalidateQueries({ queryKey: ['tenant', 'data-sources'] })}
      >
        <div className="flex min-h-0 flex-1 flex-col gap-3 p-4">
          {query.data?.message ? (
            <Card className="px-3 py-2 text-xs text-muted-foreground">
              平台数据源状态：{query.data.message}
              {query.data.allowedServices?.length ? `（允许下发服务：${query.data.allowedServices.join(', ')}）` : ''}
            </Card>
          ) : null}

          <DataTablePro
            className="min-h-0 flex-1"
            columns={columns}
            data={rows}
            rowKey={(row) => row.configId}
            loading={query.isLoading}
            pageNum={pageNum}
            pageSize={pageSize}
            total={total}
            onPageChange={setPageNum}
            onPageSizeChange={(size) => { setPageSize(size); setPageNum(1); }}
          />
        </div>
      </PlatformAccessGate>

      <Dialog open={dialogOpen} onOpenChange={setDialogOpen}>
        <DialogContent className="max-w-xl">
          <DialogHeader><DialogTitle>{isEdit ? '编辑数据源配置' : '新建数据源配置'}</DialogTitle></DialogHeader>
          <div className="grid grid-cols-2 gap-3 py-2 text-xs">
            <div className="space-y-1">
              <label className="font-medium text-muted-foreground">数据源名称 *</label>
              <Input value={form.configName} onChange={(e) => setForm((p) => ({ ...p, configName: e.target.value }))} />
            </div>
            <div className="space-y-1">
              <label className="font-medium text-muted-foreground">数据源标识 (dsKey) *</label>
              <Input value={form.dsKey} disabled={isEdit} onChange={(e) => setForm((p) => ({ ...p, dsKey: e.target.value }))} placeholder="例如 tenant_100001" />
            </div>
            <div className="col-span-2 space-y-1">
              <label className="font-medium text-muted-foreground">JDBC 连接地址 *</label>
              <Input className="font-mono text-xs" value={form.url} onChange={(e) => setForm((p) => ({ ...p, url: e.target.value }))} />
            </div>
            <div className="space-y-1">
              <label className="font-medium text-muted-foreground">数据库用户名 *</label>
              <Input value={form.username} onChange={(e) => setForm((p) => ({ ...p, username: e.target.value }))} />
            </div>
            <div className="space-y-1">
              <label className="font-medium text-muted-foreground">密码处理策略</label>
              <Select value={form.secretAction} onValueChange={(v) => setForm((p) => ({ ...p, secretAction: String(v ?? 'KEEP') as 'KEEP' | 'REPLACE' | 'CLEAR' }))}>
                <SelectTrigger><SelectValue /></SelectTrigger>
                <SelectContent>
                  <SelectItem value="REPLACE">设置 / 替换密码</SelectItem>
                  {isEdit ? <SelectItem value="KEEP">保持原密码不变</SelectItem> : null}
                  {isEdit ? <SelectItem value="CLEAR">清空密码</SelectItem> : null}
                </SelectContent>
              </Select>
            </div>
            {form.secretAction === 'REPLACE' ? (
              <div className="col-span-2 space-y-1">
                <label className="font-medium text-muted-foreground">数据库密码</label>
                <Input type="password" value={form.password} onChange={(e) => setForm((p) => ({ ...p, password: e.target.value }))} />
              </div>
            ) : null}
            <div className="space-y-1">
              <label className="font-medium text-muted-foreground">最大连接数 (1-20)</label>
              <Input type="number" min={1} max={20} value={form.maxActive} onChange={(e) => setForm((p) => ({ ...p, maxActive: e.target.value }))} />
            </div>
            <div className="space-y-1">
              <label className="font-medium text-muted-foreground">目标微服务（逗号分隔）*</label>
              <Input value={form.targetServicesText} onChange={(e) => setForm((p) => ({ ...p, targetServicesText: e.target.value }))} />
            </div>
            <div className="col-span-2 space-y-1">
              <label className="font-medium text-muted-foreground">备注</label>
              <Input value={form.remark} onChange={(e) => setForm((p) => ({ ...p, remark: e.target.value }))} />
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" onClick={() => setDialogOpen(false)}>取消</Button>
            <Button disabled={saveMutation.isPending} onClick={() => saveMutation.mutate()}>保存</Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      <Dialog open={Boolean(actionTarget)} onOpenChange={(open) => { if (!open) setActionTarget(null); }}>
        <DialogContent className="max-w-md">
          <DialogHeader>
            <DialogTitle>{actionTarget?.mode === 'register' ? '注册生效数据源' : '停用数据源'}</DialogTitle>
            <DialogDescription>
              此操作将向目标微服务下发动态数据源变更，请输入数据源标识 <strong>{actionTarget?.row.dsKey}</strong> 进行二次确认。
            </DialogDescription>
          </DialogHeader>
          <div className="py-2">
            <Input value={confirmationText} onChange={(e) => setConfirmationText(e.target.value)} placeholder={actionTarget?.row.dsKey} />
          </div>
          <DialogFooter>
            <Button variant="outline" onClick={() => setActionTarget(null)}>取消</Button>
            <Button disabled={lifecycleMutation.isPending} onClick={() => lifecycleMutation.mutate()}>确认执行</Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>
    </div>
  );
}
