import * as React from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useNavigate } from 'react-router-dom';
import {
  IconArchive,
  IconDownload,
  IconEdit,
  IconFolderPlus,
  IconHistory,
  IconPlus,
  IconRestore,
  IconSearch,
  IconSparkles,
  IconTrash,
  IconUpload,
} from '@tabler/icons-react';
import { PageHeader } from '@/components/patterns/page-header/PageHeader';
import { ResizableSplit } from '@/components/ui/resizable';
import { TreeViewClean, type TreeViewNode } from '@/components/ui/tree-view-clean';
import { CrmTable, type CrmTableColumn } from '@/components/ui/crm-table';
import { SegmentedControl } from '@/components/ui/segmented-control';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Badge } from '@/components/ui/badge';
import { Switch } from '@/components/ui/switch';
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from '@/components/ui/select';
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
} from '@/components/ui/dialog';
import { MagneticDropzone } from '@/components/ui/magnetic-dropzone';
import { Alert, AlertDescription } from '@/components/ui/alert';
import { Pagination } from '@/components/ui/pagination';
import { ConfirmAlertDialog } from '@/components/ui/confirm-alert';
import { toast } from '@/components/ui/toast';
import { useAuth } from '@/context/AuthContext';
import {
  applyDefinitionImport,
  archiveDefinition,
  createCategory,
  createDefinition,
  deleteCategory,
  deleteDefinition,
  exportDefinitionPackage,
  getCategoryTree,
  listDefinitions,
  restoreDefinition,
  saveDefinitionAsTemplate,
  updateCategory,
  updateDefinitionStatus,
  validateDefinitionImport,
} from '@/services/workflow';
import type { CategoryTreeVO, DefinitionItemVO } from '@/services/workflow/types';
import { VersionGovernanceDrawer } from './_components/governance/VersionGovernanceDrawer';

function sumCatDefs(cat: CategoryTreeVO): number {
  const self = cat.definitionCount ?? 0;
  if (!cat.children?.length) return self;
  return self + cat.children.reduce((acc, ch) => acc + sumCatDefs(ch), 0);
}

function mapCatNodes(list: CategoryTreeVO[]): TreeViewNode[] {
  return list.map((c) => ({
    id: String(c.categoryId),
    label: c.categoryName,
    count: sumCatDefs(c),
    children: c.children?.length ? mapCatNodes(c.children) : undefined,
  }));
}

export default function ProcessManagePage() {
  const navigate = useNavigate();
  const { hasPermission } = useAuth();
  const queryClient = useQueryClient();

  const canEdit = hasPermission('workflow:definition:edit');
  const canPublish = hasPermission('workflow:definition:publish');
  const canArchive = hasPermission('workflow:definition:archive');
  const canMigrate = hasPermission('workflow:definition:migrate');
  const canIo = hasPermission('workflow:definition:io');
  const canCatManage = hasPermission('workflow:category:manage');
  const canTplManage = hasPermission('workflow:template:manage');

  const [selectedCatId, setSelectedCatId] = React.useState<string>('ALL');
  const [archivedView, setArchivedView] = React.useState<'ACTIVE' | 'ARCHIVED'>('ACTIVE');
  const [statusFilter, setStatusFilter] = React.useState<string>('ALL');
  const [keyword, setKeyword] = React.useState('');
  const [pageNum, setPageNum] = React.useState(1);

  const [versionDef, setVersionDef] = React.useState<DefinitionItemVO | null>(null);
  const [confirmTarget, setConfirmTarget] = React.useState<{
    action: 'ARCHIVE' | 'DELETE' | 'DEL_CAT';
    def?: DefinitionItemVO;
    cat?: CategoryTreeVO;
  } | null>(null);

  // 新建流程弹窗
  const [createOpen, setCreateOpen] = React.useState(false);
  const [newProcName, setNewProcName] = React.useState('');
  const [newProcKey, setNewProcKey] = React.useState('');

  // 分类弹窗
  const [catDialog, setCatDialog] = React.useState<{ mode: 'CREATE' | 'EDIT'; cat?: CategoryTreeVO; parentId?: number } | null>(null);
  const [catName, setCatName] = React.useState('');
  const [catCode, setCatCode] = React.useState('');

  // 导入升级包弹窗
  const [importOpen, setImportOpen] = React.useState(false);
  const [importJson, setImportJson] = React.useState('');
  const [importStrategy, setImportStrategy] = React.useState<'SKIP' | 'OVERWRITE' | 'RENAME'>('SKIP');
  const [importCheck, setImportCheck] = React.useState<{
    valid: boolean;
    definitionCount: number;
    formCount: number;
    conflicts: string[];
    errors: string[];
  } | null>(null);

  const catQuery = useQuery({
    queryKey: ['workflow', 'categories'],
    queryFn: getCategoryTree,
  });

  const defsQuery = useQuery({
    queryKey: ['workflow', 'definitions', selectedCatId, archivedView, statusFilter, keyword, pageNum],
    queryFn: () =>
      listDefinitions({
        categoryId: selectedCatId === 'ALL' ? undefined : Number(selectedCatId),
        archivedOnly: archivedView === 'ARCHIVED',
        status: archivedView === 'ARCHIVED' || statusFilter === 'ALL' ? undefined : statusFilter,
        keyword: keyword.trim() || undefined,
        pageNum,
        pageSize: 20,
      }),
  });

  const createDefMutation = useMutation({
    mutationFn: () =>
      createDefinition({
        processName: newProcName.trim(),
        processKey: newProcKey.trim() || `wf_${Date.now().toString(36)}`,
        categoryId: selectedCatId === 'ALL' ? undefined : Number(selectedCatId),
      }),
    onSuccess: (created) => {
      toast.success(`已新建流程「${created.processName}」`);
      setCreateOpen(false);
      setNewProcName('');
      setNewProcKey('');
      void queryClient.invalidateQueries({ queryKey: ['workflow', 'definitions'] });
      navigate(`/workflow/designer?id=${encodeURIComponent(created.definitionId)}`);
    },
  });

  const statusMutation = useMutation({
    mutationFn: ({ id, status }: { id: string; status: 'ACTIVE' | 'DISABLED' }) => updateDefinitionStatus(id, status),
    onSuccess: () => {
      toast.success('流程启停状态已更新');
      void defsQuery.refetch();
    },
  });

  const archiveMutation = useMutation({
    mutationFn: (id: string) => archiveDefinition(id),
    onSuccess: () => {
      toast.success('流程已移入归档库');
      setConfirmTarget(null);
      void defsQuery.refetch();
    },
  });

  const restoreMutation = useMutation({
    mutationFn: (id: string) => restoreDefinition(id),
    onSuccess: () => {
      toast.success('流程已从归档库恢复');
      void defsQuery.refetch();
    },
  });

  const deleteDefMutation = useMutation({
    mutationFn: (id: string) => deleteDefinition(id),
    onSuccess: () => {
      toast.success('流程定义已删除');
      setConfirmTarget(null);
      void defsQuery.refetch();
    },
  });

  const saveCatMutation = useMutation({
    mutationFn: () =>
      catDialog?.mode === 'EDIT' && catDialog.cat
        ? updateCategory(catDialog.cat.categoryId, {
            parentId: catDialog.cat.parentId,
            categoryCode: catCode.trim() || catDialog.cat.categoryCode,
            categoryName: catName.trim(),
          })
        : createCategory({
            parentId: catDialog?.parentId ?? 0,
            categoryCode: catCode.trim() || `cat_${Date.now().toString(36)}`,
            categoryName: catName.trim(),
          }),
    onSuccess: () => {
      toast.success('分类保存成功');
      setCatDialog(null);
      void catQuery.refetch();
    },
  });

  const deleteCatMutation = useMutation({
    mutationFn: (catId: number) => deleteCategory(catId),
    onSuccess: () => {
      toast.success('分类已删除');
      setConfirmTarget(null);
      if (selectedCatId === String(confirmTarget?.cat?.categoryId)) setSelectedCatId('ALL');
      void catQuery.refetch();
    },
  });

  const handleExport = async (defIds: string[], name = 'cloudflow-package') => {
    try {
      const res = await exportDefinitionPackage(defIds);
      const blob = new Blob([res.packageJson], { type: 'application/json;charset=utf-8' });
      const url = URL.createObjectURL(blob);
      const a = document.createElement('a');
      a.href = url;
      a.download = `${name}.cloudflow.json`;
      document.body.appendChild(a);
      a.click();
      a.remove();
      window.setTimeout(() => URL.revokeObjectURL(url), 1000);
      toast.success(`已导出 ${res.definitionCount} 个流程与 ${res.formCount} 个关联表单`);
    } catch {
      toast.error('导出升级包失败');
    }
  };

  const applyImportMutation = useMutation({
    mutationFn: () =>
      applyDefinitionImport({
        packageJson: importJson,
        conflictStrategy: importStrategy,
        targetCategoryId: selectedCatId === 'ALL' ? undefined : Number(selectedCatId),
      }),
    onSuccess: (res) => {
      toast.success(`导入完成：新增/更新 ${res.importedCount} 项，跳过 ${res.skippedCount} 项`);
      setImportOpen(false);
      setImportJson('');
      setImportCheck(null);
      void defsQuery.refetch();
    },
  });

  const findCatById = (list: CategoryTreeVO[], id: string): CategoryTreeVO | undefined => {
    for (const c of list) {
      if (String(c.categoryId) === id) return c;
      if (c.children?.length) {
        const hit = findCatById(c.children, id);
        if (hit) return hit;
      }
    }
    return undefined;
  };

  const treeNodes: TreeViewNode[] = [
    { id: 'ALL', label: '全部分类', count: defsQuery.data?.total },
    ...mapCatNodes(catQuery.data ?? []),
  ];

  const columns: CrmTableColumn<DefinitionItemVO>[] = [
    {
      key: 'name',
      title: '流程名称 / 编码',
      render: (row) => (
        <div>
          <div className="flex items-center gap-1.5">
            <span className="font-medium text-foreground">{row.processName}</span>
            {row.hasUnpublishedDraft ? (
              <Badge tone="neutral" className="h-4 bg-amber-500/15 px-1 text-[10px] text-amber-700">
                有草稿
              </Badge>
            ) : null}
          </div>
          <div className="flex items-center gap-1.5 text-[11px] text-muted-foreground">
            <span className="font-mono">{row.processKey}</span>
            {row.businessTypeLabel ? (
              <Badge tone="neutral" className="h-4 px-1 text-[10px] font-normal">
                {row.businessTypeLabel}
              </Badge>
            ) : null}
          </div>
        </div>
      ),
    },
    {
      key: 'version',
      title: '线上版本',
      width: 108,
      render: (row) =>
        row.activeVersionNo ? (
          <Badge tone="neutral" className="font-mono text-[11px]">
            v{row.activeVersionNo} · {row.semanticVersion || '1.0.0'}
          </Badge>
        ) : (
          <span className="text-xs text-muted-foreground">未发布</span>
        ),
    },
    {
      key: 'running',
      title: '在途',
      width: 64,
      render: (row) => (
        <span className="font-mono text-xs font-medium text-foreground">{row.runningInstanceCount}</span>
      ),
    },
    {
      key: 'status',
      title: '启停',
      width: 64,
      render: (row) =>
        archivedView === 'ARCHIVED' ? (
          <Badge tone="neutral" className="h-5 text-[10px]">已归档</Badge>
        ) : (
          <div onClick={(e) => e.stopPropagation()}>
            <Switch
              checked={row.status === 'ACTIVE'}
              disabled={!canPublish}
              onCheckedChange={(c) =>
                statusMutation.mutate({ id: row.definitionId, status: c ? 'ACTIVE' : 'DISABLED' })
              }
            />
          </div>
        ),
    },
    {
      key: 'publisher',
      title: '最近发布',
      width: 120,
      render: (row) => (
        <div className="text-xs text-muted-foreground">
          <div>{row.publishedByName || '-'}</div>
          <div className="font-mono text-[10px]">{row.publishedAt?.slice(5, 16) ?? row.updateTime?.slice(5, 16) ?? '-'}</div>
        </div>
      ),
    },
    {
      key: 'actions',
      title: '操作',
      width: 196,
      align: 'right',
      render: (row) => (
        <div className="flex items-center justify-end gap-0.5" onClick={(e) => e.stopPropagation()}>
          {archivedView === 'ARCHIVED' ? (
            <>
              {canArchive ? (
                <Button type="button" variant="ghost" size="sm" className="h-7 px-2 text-xs text-primary" onClick={() => restoreMutation.mutate(row.definitionId)}>
                  <IconRestore className="mr-1 size-3.5" />
                  恢复
                </Button>
              ) : null}
              {canArchive ? (
                <Button
                  type="button"
                  variant="ghost"
                  size="icon"
                  className="size-7 text-muted-foreground hover:text-destructive"
                  onClick={() => setConfirmTarget({ action: 'DELETE', def: row })}
                >
                  <IconTrash className="size-3.5" />
                </Button>
              ) : null}
            </>
          ) : (
            <>
              {canEdit ? (
                <Button
                  type="button"
                  variant="ghost"
                  size="sm"
                  className="h-7 px-1.5 text-xs text-primary"
                  onClick={() => navigate(`/workflow/designer?id=${encodeURIComponent(row.definitionId)}`)}
                >
                  <IconEdit className="mr-0.5 size-3.5" />
                  设计
                </Button>
              ) : null}
              <Button type="button" variant="ghost" size="sm" className="h-7 px-1.5 text-xs" onClick={() => setVersionDef(row)}>
                <IconHistory className="mr-0.5 size-3.5" />
                版本
              </Button>
              {canTplManage ? (
                <Button
                  type="button"
                  variant="ghost"
                  size="icon"
                  className="size-7"
                  title="沉淀为模板"
                  onClick={() =>
                    void saveDefinitionAsTemplate(row.definitionId, { name: `${row.processName}模板` }).then(() =>
                      toast.success('已沉淀至模板市场'),
                    )
                  }
                >
                  <IconSparkles className="size-3.5" />
                </Button>
              ) : null}
              {canIo ? (
                <Button
                  type="button"
                  variant="ghost"
                  size="icon"
                  className="size-7"
                  title="导出升级包"
                  onClick={() => void handleExport([row.definitionId], row.processKey)}
                >
                  <IconDownload className="size-3.5" />
                </Button>
              ) : null}
              {canArchive ? (
                <Button
                  type="button"
                  variant="ghost"
                  size="icon"
                  className="size-7 text-muted-foreground hover:text-destructive"
                  title="归档"
                  onClick={() => setConfirmTarget({ action: 'ARCHIVE', def: row })}
                >
                  <IconArchive className="size-3.5" />
                </Button>
              ) : null}
            </>
          )}
        </div>
      ),
    },
  ];

  return (
    <div className="flex min-h-0 flex-1 flex-col">
      <PageHeader
        title="流程治理"
        subtitle="统一管理多级业务分类、流程定义台账、版本演进差异、在途实例热迁移与标准化升级包导入导出"
        actions={
          <div className="flex flex-wrap items-center gap-2">
            {canIo ? (
              <Button type="button" variant="outline" size="sm" onClick={() => setImportOpen(true)}>
                <IconUpload className="mr-1.5 size-3.5" />
                导入升级包
              </Button>
            ) : null}
            {canEdit ? (
              <Button
                type="button"
                size="sm"
                onClick={() => {
                  setNewProcName('');
                  setNewProcKey(`wf_${Date.now().toString(36)}`);
                  setCreateOpen(true);
                }}
              >
                <IconPlus className="mr-1.5 size-3.5" />
                新建流程
              </Button>
            ) : null}
          </div>
        }
      />

      <div className="flex min-h-0 flex-1 flex-col p-4">
        <div className="flex min-h-[540px] flex-1 overflow-hidden rounded-[12px] border border-border bg-card">
        <ResizableSplit
          defaultLeftWidth={240}
          left={
            <div className="flex h-full flex-col p-3">
              <div className="mb-2 flex items-center justify-between px-1">
                <span className="text-[11px] font-semibold uppercase tracking-wider text-muted-foreground">
                  多级业务分类树
                </span>
                {canCatManage ? (
                  <Button
                    type="button"
                    variant="ghost"
                    size="icon"
                    className="size-6"
                    title="新增顶级分类"
                    onClick={() => {
                      setCatName('');
                      setCatCode('');
                      setCatDialog({ mode: 'CREATE', parentId: 0 });
                    }}
                  >
                    <IconFolderPlus className="size-3.5" />
                  </Button>
                ) : null}
              </div>
              <div className="flex-1 overflow-y-auto">
                <TreeViewClean
                  nodes={treeNodes}
                  selectedId={selectedCatId}
                  onSelect={(node) => {
                    setSelectedCatId(node.id);
                    setPageNum(1);
                  }}
                  getContextMenu={
                    canCatManage
                      ? (node) => {
                          if (node.id === 'ALL') return [];
                          const cat = findCatById(catQuery.data ?? [], node.id);
                          if (!cat) return [];
                          return [
                            {
                              key: 'add-child',
                              label: '新增子分类',
                              onSelect: () => {
                                setCatName('');
                                setCatCode('');
                                setCatDialog({ mode: 'CREATE', parentId: cat.categoryId });
                              },
                            },
                            {
                              key: 'edit',
                              label: '重命名分类',
                              onSelect: () => {
                                setCatName(cat.categoryName);
                                setCatCode(cat.categoryCode);
                                setCatDialog({ mode: 'EDIT', cat });
                              },
                            },
                            {
                              key: 'delete',
                              label: '删除分类',
                              danger: true,
                              separatorBefore: true,
                              onSelect: () => setConfirmTarget({ action: 'DEL_CAT', cat }),
                            },
                          ];
                        }
                      : undefined
                  }
                />
              </div>
            </div>
          }
          center={
            <div className="flex min-w-0 flex-1 flex-col gap-3 overflow-auto p-4">
              <div className="flex flex-wrap items-center justify-between gap-2.5">
                <div className="flex flex-wrap items-center gap-2">
                  <div className="relative w-60">
                    <IconSearch className="pointer-events-none absolute left-2.5 top-2 size-4 text-muted-foreground" />
                    <Input
                      value={keyword}
                      onChange={(e) => {
                        setKeyword(e.target.value);
                        setPageNum(1);
                      }}
                      placeholder="服务端检索名称 / Key…"
                      className="h-8 pl-8 text-xs"
                    />
                  </div>
                  {archivedView === 'ACTIVE' ? (
                    <Select
                      value={statusFilter}
                      onValueChange={(v) => {
                        setStatusFilter(v);
                        setPageNum(1);
                      }}
                    >
                      <SelectTrigger className="h-8 w-32 text-xs">
                        <SelectValue />
                      </SelectTrigger>
                      <SelectContent>
                        <SelectItem value="ALL">全部状态</SelectItem>
                        <SelectItem value="ACTIVE">启用中</SelectItem>
                        <SelectItem value="DISABLED">已停用</SelectItem>
                      </SelectContent>
                    </Select>
                  ) : null}
                </div>

                <SegmentedControl
                  value={archivedView}
                  onChange={(v) => {
                    setArchivedView(v as 'ACTIVE' | 'ARCHIVED');
                    setPageNum(1);
                  }}
                  options={[
                    { value: 'ACTIVE', label: '活跃台账' },
                    { value: 'ARCHIVED', label: '归档库' },
                  ]}
                />
              </div>

              <CrmTable
                columns={columns}
                data={defsQuery.data?.items ?? []}
                loading={defsQuery.isLoading}
                rowKey={(r) => r.definitionId}
                onRowClick={(r) => setVersionDef(r)}
                emptyState={
                  <div className="py-8 text-center text-xs text-muted-foreground">
                    {archivedView === 'ARCHIVED' ? '归档库为空' : '当前分类暂无流程定义'}
                  </div>
                }
              />

              {(defsQuery.data?.total ?? 0) > 20 ? (
                <div className="flex justify-end">
                  <Pagination
                    pageNum={pageNum}
                    pageSize={20}
                    total={defsQuery.data?.total ?? 0}
                    onPageChange={setPageNum}
                  />
                </div>
              ) : null}
            </div>
          }
        />
        </div>
      </div>

      <VersionGovernanceDrawer
        open={Boolean(versionDef)}
        onOpenChange={(o) => !o && setVersionDef(null)}
        definition={versionDef}
        canPublish={canPublish}
        canMigrate={canMigrate}
      />

      {/* 新建流程弹窗 */}
      <Dialog open={createOpen} onOpenChange={setCreateOpen}>
        <DialogContent className="max-w-md">
          <DialogHeader>
            <DialogTitle>新建审批流程定义</DialogTitle>
            <DialogDescription>创建后将立即进入双模式流程设计器配置节点与权限</DialogDescription>
          </DialogHeader>
          <div className="space-y-3">
            <div className="space-y-1">
              <label className="text-xs font-medium">流程名称</label>
              <Input value={newProcName} onChange={(e) => setNewProcName(e.target.value)} placeholder="例如：固定资产采购审批" />
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium">流程编码 (processKey)</label>
              <Input value={newProcKey} onChange={(e) => setNewProcKey(e.target.value)} className="font-mono text-xs" />
            </div>
          </div>
          <DialogFooter>
            <Button type="button" variant="outline" size="sm" onClick={() => setCreateOpen(false)}>取消</Button>
            <Button
              type="button"
              size="sm"
              disabled={!newProcName.trim() || createDefMutation.isPending}
              onClick={() => createDefMutation.mutate()}
            >
              创建并进入设计器
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* 分类编辑弹窗 */}
      <Dialog open={Boolean(catDialog)} onOpenChange={(o) => !o && setCatDialog(null)}>
        <DialogContent className="max-w-sm">
          <DialogHeader>
            <DialogTitle>{catDialog?.mode === 'EDIT' ? '编辑业务分类' : '新增业务分类'}</DialogTitle>
          </DialogHeader>
          <div className="space-y-3">
            <div className="space-y-1">
              <label className="text-xs font-medium">分类名称</label>
              <Input value={catName} onChange={(e) => setCatName(e.target.value)} />
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium">分类编码</label>
              <Input value={catCode} onChange={(e) => setCatCode(e.target.value)} className="font-mono text-xs" />
            </div>
          </div>
          <DialogFooter>
            <Button type="button" variant="outline" size="sm" onClick={() => setCatDialog(null)}>取消</Button>
            <Button type="button" size="sm" disabled={!catName.trim() || saveCatMutation.isPending} onClick={() => saveCatMutation.mutate()}>
              保存分类
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* 导入 .cloudflow.json 升级包弹窗 */}
      <Dialog open={importOpen} onOpenChange={setImportOpen}>
        <DialogContent className="max-w-lg">
          <DialogHeader>
            <DialogTitle>导入标准化流程升级包 (.cloudflow.json)</DialogTitle>
            <DialogDescription>上传后先进行冲突与完整性预检，确认策略后再原子写入</DialogDescription>
          </DialogHeader>
          <div className="space-y-3">
            <MagneticDropzone
              accept=".json"
              multiple={false}
              title="拖拽或点击选择 .cloudflow.json 升级包"
              onFilesSelected={async (files) => {
                const file = files[0];
                if (!file) return;
                const text = await file.text();
                setImportJson(text);
                const check = await validateDefinitionImport({ packageJson: text, conflictStrategy: importStrategy });
                setImportCheck(check);
              }}
            />
            <div className="space-y-1">
              <label className="text-xs font-medium">重名冲突策略</label>
              <Select value={importStrategy} onValueChange={(v) => setImportStrategy(v as 'SKIP' | 'OVERWRITE' | 'RENAME')}>
                <SelectTrigger>
                  <SelectValue />
                </SelectTrigger>
                <SelectContent>
                  <SelectItem value="SKIP">跳过已存在的同名流程</SelectItem>
                  <SelectItem value="OVERWRITE">覆盖更新草稿</SelectItem>
                  <SelectItem value="RENAME">自动重命名新建副本</SelectItem>
                </SelectContent>
              </Select>
            </div>
            {importCheck ? (
              <Alert variant={importCheck.valid ? 'success' : 'error'}>
                <AlertDescription>
                  识别到 {importCheck.definitionCount} 个流程、{importCheck.formCount} 个表单。
                  {importCheck.conflicts.length > 0 ? ` 冲突：${importCheck.conflicts.join('，')}` : ''}
                  {importCheck.errors.length > 0 ? ` 错误：${importCheck.errors.join('；')}` : ''}
                </AlertDescription>
              </Alert>
            ) : null}
          </div>
          <DialogFooter>
            <Button type="button" variant="outline" size="sm" onClick={() => setImportOpen(false)}>取消</Button>
            <Button
              type="button"
              size="sm"
              disabled={!importJson || !importCheck?.valid || applyImportMutation.isPending}
              onClick={() => applyImportMutation.mutate()}
            >
              确认导入
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      <ConfirmAlertDialog
        open={Boolean(confirmTarget)}
        onOpenChange={(o) => !o && setConfirmTarget(null)}
        title={
          confirmTarget?.action === 'ARCHIVE'
            ? '确认归档流程定义'
            : confirmTarget?.action === 'DELETE'
              ? '确认永久删除流程定义'
              : '确认删除业务分类'
        }
        description={
          confirmTarget?.def
            ? `流程：${confirmTarget.def.processName} (${confirmTarget.def.processKey})`
            : `分类：${confirmTarget?.cat?.categoryName ?? ''}`
        }
        alertMessage={
          confirmTarget?.action === 'ARCHIVE'
            ? '归档后流程将从发起大厅下线，已有在途实例不受影响且可随时从归档库恢复。'
            : '若存在在途运行实例或子分类绑定，服务端将安全拦截。'
        }
        destructive
        confirmLabel="确认执行"
        loading={archiveMutation.isPending || deleteDefMutation.isPending || deleteCatMutation.isPending}
        onConfirm={() => {
          if (confirmTarget?.action === 'ARCHIVE' && confirmTarget.def) {
            archiveMutation.mutate(confirmTarget.def.definitionId);
          } else if (confirmTarget?.action === 'DELETE' && confirmTarget.def) {
            deleteDefMutation.mutate(confirmTarget.def.definitionId);
          } else if (confirmTarget?.action === 'DEL_CAT' && confirmTarget.cat) {
            deleteCatMutation.mutate(confirmTarget.cat.categoryId);
          }
        }}
      />
    </div>
  );
}
