import * as React from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { IconEdit, IconPlus, IconRefresh, IconTrash } from '@tabler/icons-react';
import { PageHeader } from '@/components/patterns/page-header/PageHeader';
import { DataTablePro, type DataTableColumn } from '@/components/patterns/data-table/DataTablePro';
import { Dialog, DialogContent, DialogFooter, DialogHeader, DialogTitle } from '@/components/ui/dialog';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Badge } from '@/components/ui/badge';
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from '@/components/ui/select';
import { toast } from '@/components/ui/toast';
import {
  deleteConfigs,
  getConfigPage,
  saveConfig,
  type SysConfigVO,
} from '@/services/system/config';
import { getErrorMessage } from '@/utils/errorMessage';

export default function ParamConfigPage() {
  const queryClient = useQueryClient();
  const [pageNum, setPageNum] = React.useState(1);
  const [pageSize, setPageSize] = React.useState(20);
  const [keyword, setKeyword] = React.useState('');
  const [configType, setConfigType] = React.useState('ALL');
  const [dialogOpen, setDialogOpen] = React.useState(false);
  const [editing, setEditing] = React.useState<SysConfigVO | null>(null);
  const [form, setForm] = React.useState({
    configName: '',
    configKey: '',
    configValue: '',
    configType: 'N',
    remark: '',
  });

  const query = useQuery({
    queryKey: ['config', 'params', pageNum, pageSize, keyword, configType],
    queryFn: () =>
      getConfigPage({
        pageNum,
        pageSize,
        configName: keyword.trim() || undefined,
        configType: configType === 'ALL' ? undefined : configType,
      }),
  });

  const saveMutation = useMutation({
    mutationFn: () =>
      saveConfig(editing ? { ...form, configId: editing.configId } : form, Boolean(editing)),
    onSuccess: async () => {
      toast.success(editing ? '参数已更新' : '参数已创建');
      setDialogOpen(false);
      await queryClient.invalidateQueries({ queryKey: ['config', 'params'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '保存参数失败')),
  });

  const deleteMutation = useMutation({
    mutationFn: (configId: number) => deleteConfigs([configId]),
    onSuccess: async () => {
      toast.success('参数已删除');
      await queryClient.invalidateQueries({ queryKey: ['config', 'params'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '删除参数失败')),
  });

  const columns: DataTableColumn<SysConfigVO>[] = [
    { key: 'configName', title: '参数名称', render: (row) => <span className="font-medium">{row.configName}</span> },
    { key: 'configKey', title: '参数键名', render: (row) => <span className="font-mono text-xs">{row.configKey}</span> },
    { key: 'configValue', title: '参数键值', render: (row) => <span className="font-mono text-xs">{row.configValue}</span> },
    {
      key: 'configType',
      title: '系统内置',
      width: 90,
      render: (row) => <Badge tone={row.configType === 'Y' ? 'purple' : 'neutral'}>{row.configType === 'Y' ? '内置' : '自定义'}</Badge>,
    },
    { key: 'remark', title: '备注', render: (row) => <span className="text-muted-foreground">{row.remark || '-'}</span> },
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
                configName: row.configName,
                configKey: row.configKey,
                configValue: row.configValue,
                configType: row.configType || 'N',
                remark: row.remark || '',
              });
              setDialogOpen(true);
            }}
          >
            <IconEdit className="size-3.5" />
          </Button>
          <Button size="icon-xs" variant="ghost" onClick={() => deleteMutation.mutate(row.configId)}>
            <IconTrash className="size-3.5 text-destructive" />
          </Button>
        </div>
      ),
    },
  ];

  return (
    <div className="flex min-h-0 flex-1 flex-col">
      <PageHeader
        title="系统参数配置"
        actions={
          <>
            <Button size="sm" variant="outline" onClick={() => void query.refetch()}>
              <IconRefresh className="size-3.5" />
              刷新
            </Button>
            <Button
              size="sm"
              onClick={() => {
                setEditing(null);
                setForm({ configName: '', configKey: '', configValue: '', configType: 'N', remark: '' });
                setDialogOpen(true);
              }}
            >
              <IconPlus className="size-3.5" />
              新建参数
            </Button>
          </>
        }
        filterBar={
          <div className="flex flex-wrap items-center gap-2">
            <Input
              value={keyword}
              onChange={(e) => { setKeyword(e.target.value); setPageNum(1); }}
              placeholder="搜索参数名称…"
              className="w-60"
            />
            <Select value={configType} onValueChange={(v) => { setConfigType(v || 'ALL'); setPageNum(1); }}>
              <SelectTrigger className="w-32"><SelectValue placeholder="类型" /></SelectTrigger>
              <SelectContent>
                <SelectItem value="ALL">全部类型</SelectItem>
                <SelectItem value="Y">系统内置</SelectItem>
                <SelectItem value="N">自定义</SelectItem>
              </SelectContent>
            </Select>
          </div>
        }
      />

      <div className="flex min-h-0 flex-1 flex-col p-4">
        <DataTablePro
          className="min-h-0 flex-1"
          columns={columns}
          data={query.data?.items ?? []}
          rowKey={(row) => row.configId}
          loading={query.isLoading}
          pageNum={pageNum}
          pageSize={pageSize}
          total={query.data?.total ?? 0}
          onPageChange={setPageNum}
          onPageSizeChange={(size) => { setPageSize(size); setPageNum(1); }}
        />
      </div>

      <Dialog open={dialogOpen} onOpenChange={setDialogOpen}>
        <DialogContent>
          <DialogHeader><DialogTitle>{editing ? '编辑参数' : '新建参数'}</DialogTitle></DialogHeader>
          <div className="space-y-3 py-2">
            <div className="space-y-1">
              <label className="text-xs font-medium text-muted-foreground">参数名称</label>
              <Input value={form.configName} onChange={(e) => setForm((p) => ({ ...p, configName: e.target.value }))} />
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-muted-foreground">参数键名</label>
              <Input value={form.configKey} onChange={(e) => setForm((p) => ({ ...p, configKey: e.target.value }))} />
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-muted-foreground">参数键值</label>
              <Input value={form.configValue} onChange={(e) => setForm((p) => ({ ...p, configValue: e.target.value }))} />
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-muted-foreground">备注</label>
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
