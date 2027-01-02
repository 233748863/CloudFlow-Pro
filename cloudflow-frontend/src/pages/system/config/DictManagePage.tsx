import * as React from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { IconBook2, IconEdit, IconHistory, IconPlus, IconRefresh, IconSearch, IconTrash } from '@tabler/icons-react';
import { PageHeader } from '@/components/patterns/page-header/PageHeader';
import { DataTablePro, type DataTableColumn } from '@/components/patterns/data-table/DataTablePro';
import { DetailDrawer } from '@/components/patterns/detail-drawer/DetailDrawer';
import { ApprovalStatusBadge } from '@/components/patterns/workflow';
import { ConfirmAlertDialog } from '@/components/ui/confirm-alert';
import { Dialog, DialogContent, DialogFooter, DialogHeader, DialogTitle } from '@/components/ui/dialog';
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from '@/components/ui/select';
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
  const [itemKeyword, setItemKeyword] = React.useState('');
  const [itemStatusFilter, setItemStatusFilter] = React.useState('ALL');
  const [selectedType, setSelectedType] = React.useState<SysDictTypeVO | null>(null);
  const [versionDrawerOpen, setVersionDrawerOpen] = React.useState(false);
  const [deleteTypeTarget, setDeleteTypeTarget] = React.useState<SysDictTypeVO | null>(null);
  const [deleteDataTarget, setDeleteDataTarget] = React.useState<SysDictDataVO | null>(null);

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
      setDeleteTypeTarget(null);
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
      setDeleteDataTarget(null);
      await queryClient.invalidateQueries({ queryKey: ['config', 'dict-data', selectedType?.dictType] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '删除字典项失败')),
  });

  const allDictItems = dataQuery.data ?? [];
  const enabledItemCount = React.useMemo(
    () => allDictItems.filter((item) => item.status === '0').length,
    [allDictItems],
  );
  const filteredDictItems = React.useMemo(() => {
    const q = itemKeyword.trim().toLowerCase();
    return allDictItems.filter((item) => {
      if (itemStatusFilter !== 'ALL' && (item.status || '0') !== itemStatusFilter) {
        return false;
      }
      if (!q) return true;
      return (
        item.dictLabel.toLowerCase().includes(q)
        || item.dictValue.toLowerCase().includes(q)
        || (item.remark || '').toLowerCase().includes(q)
      );
    });
  }, [allDictItems, itemKeyword, itemStatusFilter]);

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
          <Button size="icon-xs" variant="ghost" title="删除字典项" onClick={() => setDeleteDataTarget(row)}>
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
        subtitle="集中维护业务枚举与下拉选项键值，支持多版本快照审计与一键回滚"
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
                  setDataForm({ dictLabel: '', dictValue: '', dictSort: allDictItems.length + 1, status: '0', remark: '' });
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

      <div className="grid min-h-0 flex-1 grid-cols-1 gap-3 overflow-hidden p-4 lg:grid-cols-[280px_minmax(0,1fr)]">
        <div className="flex min-h-0 flex-col rounded-[8px] border border-border bg-card">
          <div className="flex items-center justify-between border-b border-border px-3 py-2.5">
            <span className="text-xs font-semibold text-foreground">字典类型 ({types.length})</span>
            <Badge tone="neutral">{typesQuery.data?.total ?? types.length} 组</Badge>
          </div>
          <div className="border-b border-border p-2.5">
            <div className="relative">
              <IconSearch className="pointer-events-none absolute left-2.5 top-1/2 size-3.5 -translate-y-1/2 text-muted-foreground" />
              <Input
                value={keyword}
                onChange={(e) => setKeyword(e.target.value)}
                placeholder="搜索字典名称或编码…"
                className="h-8 pl-8 text-xs"
              />
            </div>
          </div>
          <div className="min-h-0 flex-1 space-y-1 overflow-y-auto p-2">
            {types.length === 0 ? (
              <div className="py-10 text-center text-xs text-muted-foreground">
                {typesQuery.isLoading ? '加载字典类型中…' : '未找到匹配的字典类型'}
              </div>
            ) : (
              types.map((item) => {
                const active = selectedType?.dictId === item.dictId;
                return (
                  <div
                    key={item.dictId}
                    onClick={() => {
                      setSelectedType(item);
                      setItemKeyword('');
                      setItemStatusFilter('ALL');
                    }}
                    className={cn(
                      'group flex cursor-pointer items-center justify-between gap-2 rounded-[6px] px-2.5 py-2 transition-colors',
                      active
                        ? 'bg-primary/10 text-primary ring-1 ring-primary/20'
                        : 'text-foreground hover:bg-muted/80',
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
                        title="编辑字典类型"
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
                        title="删除字典类型"
                        onClick={(e) => {
                          e.stopPropagation();
                          setDeleteTypeTarget(item);
                        }}
                      >
                        <IconTrash className="size-3 text-destructive" />
                      </Button>
                    </div>
                  </div>
                );
              })
            )}
          </div>
        </div>

        <div className="flex min-h-0 flex-col overflow-hidden rounded-[8px] border border-border bg-card">
          <div className="flex flex-wrap items-center justify-between gap-3 border-b border-border px-4 py-3">
            <div className="min-w-0 space-y-1">
              <div className="flex flex-wrap items-center gap-2">
                <IconBook2 className="size-4 shrink-0 text-primary" stroke={1.75} />
                <span className="truncate text-sm font-semibold text-foreground">
                  {selectedType ? selectedType.dictName : '请选择左侧字典类型'}
                </span>
                {selectedType ? (
                  <>
                    <Badge tone="info" className="font-mono">{selectedType.dictType}</Badge>
                    <Badge tone={selectedType.status === '0' ? 'success' : 'neutral'} dot>
                      {selectedType.status === '0' ? '启用' : '停用'}
                    </Badge>
                  </>
                ) : null}
              </div>
              <div className="text-xs text-muted-foreground">
                {selectedType?.remark || '用于系统表单与业务字段的标准化选项映射，修改即时生效并可按版本回滚'}
              </div>
            </div>

            {selectedType ? (
              <div className="flex shrink-0 items-center gap-2">
                <div className="rounded-[6px] border border-border bg-muted/30 px-2.5 py-1 text-xs tabular-nums">
                  <span className="text-muted-foreground">共 </span>
                  <span className="font-semibold text-foreground">{allDictItems.length}</span>
                  <span className="text-muted-foreground"> 项 · 启用 </span>
                  <span className="font-semibold text-emerald-600 dark:text-emerald-400">{enabledItemCount}</span>
                </div>
                <Button
                  size="sm"
                  variant="outline"
                  onClick={() => {
                    setEditingType(selectedType);
                    setTypeForm({
                      dictName: selectedType.dictName,
                      dictType: selectedType.dictType,
                      status: selectedType.status || '0',
                      remark: selectedType.remark || '',
                    });
                    setTypeDialogOpen(true);
                  }}
                >
                  <IconEdit className="size-3.5" />
                  编辑字典
                </Button>
                <Button size="sm" variant="outline" onClick={() => void dataQuery.refetch()}>
                  <IconRefresh className="size-3.5" />
                  刷新
                </Button>
              </div>
            ) : null}
          </div>

          <div className="flex flex-wrap items-center justify-between gap-2 border-b border-border/80 bg-muted/20 px-4 py-2.5">
            <div className="flex flex-wrap items-center gap-2">
              <div className="relative w-60">
                <IconSearch className="pointer-events-none absolute left-2.5 top-1/2 size-3.5 -translate-y-1/2 text-muted-foreground" />
                <Input
                  value={itemKeyword}
                  onChange={(e) => setItemKeyword(e.target.value)}
                  placeholder="搜索标签、键值或备注…"
                  className="h-8 pl-8 text-xs"
                />
              </div>
              <Select value={itemStatusFilter} onValueChange={(v) => setItemStatusFilter(v || 'ALL')}>
                <SelectTrigger className="h-8 w-28 text-xs">
                  <SelectValue placeholder="全部状态" />
                </SelectTrigger>
                <SelectContent>
                  <SelectItem value="ALL">全部状态</SelectItem>
                  <SelectItem value="0">启用</SelectItem>
                  <SelectItem value="1">停用</SelectItem>
                </SelectContent>
              </Select>
            </div>
            <div className="text-xs text-muted-foreground tabular-nums">
              当前展示 {filteredDictItems.length} / {allDictItems.length} 条字典项
            </div>
          </div>

          <div className="flex min-h-0 flex-1 flex-col p-3">
            <DataTablePro
              className="min-h-0 flex-1"
              columns={columns}
              data={filteredDictItems}
              rowKey={(row) => row.dictCode}
              loading={dataQuery.isLoading}
              emptyTitle={selectedType ? '当前字典暂无匹配项' : '尚未选择字典类型'}
              emptyDescription={selectedType ? '点击右上角「新建字典项」补充业务枚举值，或清空筛选条件重试' : '请从左侧列表选择一个字典类型查看或维护其键值项'}
            />
          </div>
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

      <ConfirmAlertDialog
        open={Boolean(deleteTypeTarget)}
        onOpenChange={(open) => { if (!open) setDeleteTypeTarget(null); }}
        title="删除字典类型"
        description={`确定删除字典类型「${deleteTypeTarget?.dictName ?? ''}（${deleteTypeTarget?.dictType ?? ''}）」及其下属字典项吗？此操作不可撤销。`}
        destructive
        confirmLabel="确认删除"
        loading={deleteTypeMutation.isPending}
        onConfirm={() => {
          if (deleteTypeTarget) deleteTypeMutation.mutate(deleteTypeTarget.dictId);
        }}
      />

      <ConfirmAlertDialog
        open={Boolean(deleteDataTarget)}
        onOpenChange={(open) => { if (!open) setDeleteDataTarget(null); }}
        title="删除字典项"
        description={`确定删除字典项「${deleteDataTarget?.dictLabel ?? ''}（${deleteDataTarget?.dictValue ?? ''}）」吗？`}
        destructive
        confirmLabel="确认删除"
        loading={deleteDataMutation.isPending}
        onConfirm={() => {
          if (deleteDataTarget) deleteDataMutation.mutate(deleteDataTarget.dictCode);
        }}
      />
    </div>
  );
}
