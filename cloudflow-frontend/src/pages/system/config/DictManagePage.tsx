import * as React from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { IconEdit, IconHistory, IconPlus, IconRefresh, IconTrash } from '@tabler/icons-react';
import { PageHeader } from '@/components/patterns/page-header/PageHeader';
import { DataTablePro, type DataTableColumn } from '@/components/patterns/data-table/DataTablePro';
import { DetailDrawer } from '@/components/patterns/detail-drawer/DetailDrawer';
import { ApprovalStatusBadge } from '@/components/patterns/workflow';
import { Dialog, DialogContent, DialogFooter, DialogHeader, DialogTitle } from '@/components/ui/dialog';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Badge } from '@/components/ui/badge';
import { toast } from '@/components/ui/toast';
import { cn } from '@/lib/utils';
import {
  deleteDictData,
  deleteDictTypes,
  getDictDataList,
  getDictTypePage,
  getDictTypeVersions,
  rollbackDictVersion,
  saveDictData,
  saveDictType,
  type SysDictDataVO,
  type SysDictTypeVO,
} from '@/services/system/config';
import { getErrorMessage } from '@/utils/errorMessage';

export default function DictManagePage() {
  const queryClient = useQueryClient();
  const [keyword, setKeyword] = React.useState('');
  const [selectedType, setSelectedType] = React.useState<SysDictTypeVO | null>(null);
  const [versionDrawerOpen, setVersionDrawerOpen] = React.useState(false);

  const [typeDialogOpen, setTypeDialogOpen] = React.useState(false);
  const [editingType, setEditingType] = React.useState<SysDictTypeVO | null>(null);
  const [typeForm, setTypeForm] = React.useState({ dictName: '', dictType: '', status: '0', remark: '' });

  const [dataDialogOpen, setDataDialogOpen] = React.useState(false);
  const [editingData, setEditingData] = React.useState<SysDictDataVO | null>(null);
  const [dataForm, setDataForm] = React.useState({ dictLabel: '', dictValue: '', dictSort: 1, status: '0', remark: '' });

  const typesQuery = useQuery({
    queryKey: ['config', 'dict-types', keyword],
    queryFn: () => getDictTypePage({ pageNum: 1, pageSize: 100, dictName: keyword.trim() || undefined }),
  });

  const types = typesQuery.data?.items ?? [];

  React.useEffect(() => {
    if (!selectedType && types.length > 0) {
      setSelectedType(types[0]);
    }
  }, [types, selectedType]);

  const dataQuery = useQuery({
    queryKey: ['config', 'dict-data', selectedType?.dictType],
    queryFn: () => getDictDataList(selectedType?.dictType),
    enabled: Boolean(selectedType?.dictType),
  });

  const versionsQuery = useQuery({
    queryKey: ['config', 'dict-versions', selectedType?.dictType],
    queryFn: () => getDictTypeVersions(selectedType!.dictType),
    enabled: versionDrawerOpen && Boolean(selectedType?.dictType),
  });

  const saveTypeMutation = useMutation({
    mutationFn: () =>
      saveDictType(
        editingType ? { ...typeForm, dictId: editingType.dictId, version: editingType.version } : typeForm,
        Boolean(editingType),
      ),
    onSuccess: async () => {
      toast.success('字典类型已保存');
      setTypeDialogOpen(false);
      await queryClient.invalidateQueries({ queryKey: ['config', 'dict-types'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '保存字典类型失败')),
  });

  const deleteTypeMutation = useMutation({
    mutationFn: (dictId: number) => deleteDictTypes([dictId]),
    onSuccess: async () => {
      toast.success('字典类型已删除');
      setSelectedType(null);
      await queryClient.invalidateQueries({ queryKey: ['config', 'dict-types'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '删除字典类型失败')),
  });

  const saveDataMutation = useMutation({
    mutationFn: () =>
      saveDictData(
        {
          ...dataForm,
          dictType: selectedType!.dictType,
          dictCode: editingData?.dictCode,
          version: editingData?.version,
        },
        Boolean(editingData),
      ),
    onSuccess: async () => {
      toast.success('字典项已保存');
      setDataDialogOpen(false);
      await queryClient.invalidateQueries({ queryKey: ['config', 'dict-data', selectedType?.dictType] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '保存字典项失败')),
  });

  const deleteDataMutation = useMutation({
    mutationFn: (dictCode: number) => deleteDictData([dictCode]),
    onSuccess: async () => {
      toast.success('字典项已删除');
      await queryClient.invalidateQueries({ queryKey: ['config', 'dict-data', selectedType?.dictType] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '删除字典项失败')),
  });

  const rollbackMutation = useMutation({
    mutationFn: (versionId: number) => rollbackDictVersion(versionId),
    onSuccess: async () => {
      toast.success('已回滚至目标字典版本');
      setVersionDrawerOpen(false);
      await queryClient.invalidateQueries({ queryKey: ['config', 'dict-data', selectedType?.dictType] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '版本回滚失败')),
  });

  const columns: DataTableColumn<SysDictDataVO>[] = [
    { key: 'dictLabel', title: '标签', render: (row) => <span className="font-medium">{row.dictLabel}</span> },
    { key: 'dictValue', title: '键值', render: (row) => <span className="font-mono text-xs">{row.dictValue}</span> },
    { key: 'dictSort', title: '排序', width: 70, render: (row) => <span className="tabular-nums">{row.dictSort ?? 0}</span> },
    {
      key: 'status',
      title: '状态',
      width: 90,
      render: (row) => <Badge tone={row.status === '0' ? 'success' : 'neutral'}>{row.status === '0' ? '启用' : '停用'}</Badge>,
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
              setEditingData(row);
              setDataForm({
                dictLabel: row.dictLabel,
                dictValue: row.dictValue,
                dictSort: row.dictSort ?? 1,
                status: row.status || '0',
                remark: row.remark || '',
              });
              setDataDialogOpen(true);
            }}
          >
            <IconEdit className="size-3.5" />
          </Button>
          <Button size="icon-xs" variant="ghost" onClick={() => deleteDataMutation.mutate(row.dictCode)}>
            <IconTrash className="size-3.5 text-destructive" />
          </Button>
        </div>
      ),
    },
  ];

  return (
    <div className="flex min-h-0 flex-1 flex-col">
      <PageHeader
        title="数据字典管理"
        actions={
          <>
            {selectedType ? (
              <Button size="sm" variant="outline" onClick={() => setVersionDrawerOpen(true)}>
                <IconHistory className="size-3.5" />
                版本历史
              </Button>
            ) : null}
            <Button
              size="sm"
              variant="outline"
              onClick={() => {
                setEditingType(null);
                setTypeForm({ dictName: '', dictType: '', status: '0', remark: '' });
                setTypeDialogOpen(true);
              }}
            >
              <IconPlus className="size-3.5" />
              新建字典类型
            </Button>
            {selectedType ? (
              <Button
                size="sm"
                onClick={() => {
                  setEditingData(null);
                  setDataForm({ dictLabel: '', dictValue: '', dictSort: 1, status: '0', remark: '' });
                  setDataDialogOpen(true);
                }}
              >
                <IconPlus className="size-3.5" />
                新建字典项
              </Button>
            ) : null}
          </>
        }
      />

      <div className="grid min-h-0 flex-1 grid-cols-1 gap-3 p-4 lg:grid-cols-[280px_minmax(0,1fr)]">
        <div className="flex min-h-0 flex-col rounded-[8px] border border-border bg-card">
          <div className="border-b border-border p-2.5">
            <Input
              value={keyword}
              onChange={(e) => setKeyword(e.target.value)}
              placeholder="搜索字典类型…"
            />
          </div>
          <div className="min-h-0 flex-1 space-y-1 overflow-y-auto p-2">
            {types.map((item) => {
              const active = selectedType?.dictId === item.dictId;
              return (
                <div
                  key={item.dictId}
                  onClick={() => setSelectedType(item)}
                  className={cn(
                    'group flex cursor-pointer items-center justify-between gap-2 rounded-[6px] px-2.5 py-2 transition-colors',
                    active ? 'bg-[#EFF6FF] text-[#1D4ED8]' : 'hover:bg-muted/80',
                  )}
                >
                  <div className="min-w-0">
                    <div className="truncate text-[13px] font-medium">{item.dictName}</div>
                    <div className="truncate font-mono text-[11px] text-muted-foreground">{item.dictType}</div>
                  </div>
                  <div className="hidden shrink-0 items-center gap-0.5 group-hover:flex">
                    <Button
                      size="icon-xs"
                      variant="ghost"
                      onClick={(e) => {
                        e.stopPropagation();
                        setEditingType(item);
                        setTypeForm({
                          dictName: item.dictName,
                          dictType: item.dictType,
                          status: item.status || '0',
                          remark: item.remark || '',
                        });
                        setTypeDialogOpen(true);
                      }}
                    >
                      <IconEdit className="size-3" />
                    </Button>
                    <Button
                      size="icon-xs"
                      variant="ghost"
                      onClick={(e) => {
                        e.stopPropagation();
                        deleteTypeMutation.mutate(item.dictId);
                      }}
                    >
                      <IconTrash className="size-3 text-destructive" />
                    </Button>
                  </div>
                </div>
              );
            })}
          </div>
        </div>

        <div className="flex min-h-0 flex-col gap-2">
          <div className="flex items-center justify-between">
            <div className="text-xs font-medium text-muted-foreground">
              当前字典：{selectedType ? `${selectedType.dictName} (${selectedType.dictType})` : '未选择'}
            </div>
            <Button size="sm" variant="outline" onClick={() => void dataQuery.refetch()}>
              <IconRefresh className="size-3.5" />
              刷新
            </Button>
          </div>
          <DataTablePro
            className="min-h-0 flex-1"
            columns={columns}
            data={dataQuery.data ?? []}
            rowKey={(row) => row.dictCode}
            loading={dataQuery.isLoading}
          />
        </div>
      </div>

      <Dialog open={typeDialogOpen} onOpenChange={setTypeDialogOpen}>
        <DialogContent>
          <DialogHeader><DialogTitle>{editingType ? '编辑字典类型' : '新建字典类型'}</DialogTitle></DialogHeader>
          <div className="space-y-3 py-2">
            <div className="space-y-1">
              <label className="text-xs font-medium text-muted-foreground">字典名称</label>
              <Input value={typeForm.dictName} onChange={(e) => setTypeForm((p) => ({ ...p, dictName: e.target.value }))} />
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-muted-foreground">字典类型编码</label>
              <Input value={typeForm.dictType} onChange={(e) => setTypeForm((p) => ({ ...p, dictType: e.target.value }))} />
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-muted-foreground">备注</label>
              <Input value={typeForm.remark} onChange={(e) => setTypeForm((p) => ({ ...p, remark: e.target.value }))} />
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" onClick={() => setTypeDialogOpen(false)}>取消</Button>
            <Button disabled={saveTypeMutation.isPending} onClick={() => saveTypeMutation.mutate()}>保存</Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      <Dialog open={dataDialogOpen} onOpenChange={setDataDialogOpen}>
        <DialogContent>
          <DialogHeader><DialogTitle>{editingData ? '编辑字典项' : '新建字典项'}</DialogTitle></DialogHeader>
          <div className="space-y-3 py-2">
            <div className="space-y-1">
              <label className="text-xs font-medium text-muted-foreground">标签名称</label>
              <Input value={dataForm.dictLabel} onChange={(e) => setDataForm((p) => ({ ...p, dictLabel: e.target.value }))} />
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-muted-foreground">数据键值</label>
              <Input value={dataForm.dictValue} onChange={(e) => setDataForm((p) => ({ ...p, dictValue: e.target.value }))} />
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-muted-foreground">排序</label>
              <Input type="number" value={dataForm.dictSort} onChange={(e) => setDataForm((p) => ({ ...p, dictSort: Number(e.target.value) }))} />
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-muted-foreground">备注</label>
              <Input value={dataForm.remark} onChange={(e) => setDataForm((p) => ({ ...p, remark: e.target.value }))} />
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" onClick={() => setDataDialogOpen(false)}>取消</Button>
            <Button disabled={saveDataMutation.isPending} onClick={() => saveDataMutation.mutate()}>保存</Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      <DetailDrawer
        open={versionDrawerOpen}
        onOpenChange={setVersionDrawerOpen}
        title={`字典版本历史 - ${selectedType?.dictName || ''}`}
        description={selectedType?.dictType}
        size="md"
      >
        <div className="space-y-2">
          {(versionsQuery.data ?? []).map((v) => (
            <div key={v.versionId} className="flex items-center justify-between rounded-[6px] border border-border px-3 py-2.5 text-xs">
              <div>
                <div className="flex items-center gap-1.5 font-semibold">
                  <span>v{v.versionNo}</span>
                  {(v as { instanceId?: string; processInstanceId?: string }).instanceId ||
                  (v as { processInstanceId?: string }).processInstanceId ? (
                    <ApprovalStatusBadge
                      instanceId={
                        (v as { instanceId?: string; processInstanceId?: string }).instanceId
                        ?? (v as { processInstanceId?: string }).processInstanceId
                      }
                      status={(v as { approvalStatus?: string }).approvalStatus ?? 'PASSED'}
                    />
                  ) : null}
                </div>
                <div className="text-muted-foreground">{v.changeReason || '字典变更快照'} · {v.createTime || '-'}</div>
              </div>
              <Button size="xs" variant="outline" disabled={rollbackMutation.isPending} onClick={() => rollbackMutation.mutate(v.versionId)}>
                回滚至此版本
              </Button>
            </div>
          ))}
        </div>
      </DetailDrawer>
    </div>
  );
}
