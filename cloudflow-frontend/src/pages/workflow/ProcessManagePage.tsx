import * as React from 'react';
import { useNavigate, useParams } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  IconArchive,
  IconCircleCheck,
  IconClock,
  IconDownload,
  IconEdit,
  IconFlame,
  IconFolder,
  IconFolderPlus,
  IconGitBranch,
  IconHistory,
  IconLayoutGrid,
  IconList,
  IconPlus,
  IconRefresh,
  IconRestore,
  IconRocket,
  IconSearch,
  IconTrash,
  IconUpload,
} from '@tabler/icons-react';
import {
  analyzeWorkflowHotUpdate,
  archiveWorkflowDefinitions,
  compareWorkflowVersions,
  createProcessCategory,
  deleteProcessCategory,
  deleteProcessDefinitionById,
  deployProcessDefinitionById,
  executeWorkflowHotUpdate,
  exportWorkflowDefinitionFile,
  importWorkflowDefinitionFile,
  listArchivedDefinitions,
  listProcessCategories,
  listProcessDefinitions,
  listWorkflowHotUpdateHistory,
  listWorkflowVersions,
  prepareWorkflowHotUpdate,
  restoreArchivedDefinitions,
  rollbackWorkflowVersion,
  updateProcessCategory,
  type HotUpdateResultData,
  type ProcessCategoryItem,
  type ProcessDefinitionItem,
  type WorkflowVersionComparison,
} from '@/services/workflow/definitions';
import { PageHeader } from '@/components/patterns/page-header/PageHeader';
import { CrmTable, type CrmTableColumn } from '@/components/ui/crm-table';
import { Pagination } from '@/components/ui/pagination';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Badge } from '@/components/ui/badge';
import { KpiBoard, type KpiStatItem } from '@/components/ui/kpi-board';
import { SegmentedControl } from '@/components/ui/segmented-control';
import { GlassFolder } from '@/components/ui/glass-folder';
import { Skeleton } from '@/components/ui/skeleton';
import {
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
} from '@/components/ui/select';
import {
  WORKFLOW_CATEGORY_LABELS,
  WORKFLOW_STATUS_LABELS,
  labelOf,
} from '@/lib/enum-labels';
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
} from '@/components/ui/dialog';
import {
  Sheet,
  SheetContent,
  SheetDescription,
  SheetHeader,
  SheetTitle,
} from '@/components/ui/sheet';
import { Tabs, TabsContent, TabsList, TabsTrigger } from '@/components/ui/tabs';
import { toast } from '@/components/ui/toast';
import { cn } from '@/lib/utils';

export function ProcessManagePage() {
  const navigate = useNavigate();
  const routeParams = useParams<{ workflowId?: string }>();
  const queryClient = useQueryClient();

  const [selectedCategoryId, setSelectedCategoryId] = React.useState<number | null>(null);
  const [viewMode, setViewMode] = React.useState<'TABLE' | 'GALLERY'>('TABLE');
  const [keyword, setKeyword] = React.useState('');
  const [pageNum, setPageNum] = React.useState(1);
  const [pageSize, setPageSize] = React.useState(20);

  // 分类编辑弹窗
  const [catDialogOpen, setCatDialogOpen] = React.useState(false);
  const [editingCat, setEditingCat] = React.useState<ProcessCategoryItem | null>(null);
  const [catName, setCatName] = React.useState('');
  const [catCode, setCatCode] = React.useState('');
  const [catSort, setCatSort] = React.useState('10');

  // 版本与热迁移治理抽屉
  const [govTarget, setGovTarget] = React.useState<ProcessDefinitionItem | null>(null);
  const [compareFromId, setCompareFromId] = React.useState('');
  const [compareToId, setCompareToId] = React.useState('');
  const [comparison, setComparison] = React.useState<WorkflowVersionComparison | null>(null);
  const [hotFromVer, setHotFromVer] = React.useState('1');
  const [hotToVer, setHotToVer] = React.useState('2');
  const [hotMode, setHotMode] = React.useState<'COMPATIBLE_ONLY' | 'FORCE_MIGRATE' | 'SKIP_INCOMPATIBLE'>('COMPATIBLE_ONLY');
  const [hotAnalysis, setHotAnalysis] = React.useState<HotUpdateResultData | null>(null);

  // 归档抽屉
  const [archiveOpen, setArchiveOpen] = React.useState(false);

  const categoriesQuery = useQuery({
    queryKey: ['workflow', 'categories'],
    queryFn: () => listProcessCategories(),
  });

  const defsQuery = useQuery({
    queryKey: ['workflow', 'definitions', selectedCategoryId, keyword, pageNum, pageSize],
    queryFn: () =>
      listProcessDefinitions({
        pageNum,
        pageSize,
        keyword: keyword.trim() || undefined,
      }),
    placeholderData: (prev) => prev,
  });

  // 支持 /workflow/versions/:workflowId 直达对应流程的版本抽屉
  React.useEffect(() => {
    if (!routeParams.workflowId || !defsQuery.data?.items) return;
    const match = defsQuery.data.items.find((d) => d.definitionId === routeParams.workflowId);
    if (match) setGovTarget(match);
  }, [routeParams.workflowId, defsQuery.data?.items]);

  const versionsQuery = useQuery({
    queryKey: ['workflow', 'versions', govTarget?.definitionId],
    queryFn: () => listWorkflowVersions(govTarget!.definitionId),
    enabled: Boolean(govTarget?.definitionId),
  });

  const hotHistoryQuery = useQuery({
    queryKey: ['workflow', 'hot-history', govTarget?.processKey],
    queryFn: () => listWorkflowHotUpdateHistory(govTarget!.processKey),
    enabled: Boolean(govTarget?.processKey),
  });

  const archivedQuery = useQuery({
    queryKey: ['workflow', 'archived'],
    queryFn: () => listArchivedDefinitions({ pageNum: 1, pageSize: 50 }),
    enabled: archiveOpen,
  });

  const filteredDefs = React.useMemo(() => {
    const items = defsQuery.data?.items ?? [];
    if (selectedCategoryId === null) return items;
    return items.filter((d) => d.categoryId === selectedCategoryId);
  }, [defsQuery.data?.items, selectedCategoryId]);

  const saveCatMutation = useMutation({
    mutationFn: () => {
      if (!catName.trim() || !catCode.trim()) throw new Error('分类名称与编码不能为空');
      const payload = {
        categoryId: editingCat?.categoryId,
        parentId: 0,
        categoryName: catName.trim(),
        categoryCode: catCode.trim(),
        sortOrder: Number(catSort) || 10,
        status: '0',
      };
      return editingCat ? updateProcessCategory(payload) : createProcessCategory(payload);
    },
    onSuccess: () => {
      toast({ message: editingCat ? '分类已更新' : '分类已创建', state: 'success' });
      setCatDialogOpen(false);
      void queryClient.invalidateQueries({ queryKey: ['workflow', 'categories'] });
    },
    onError: (err) => toast({ message: err instanceof Error ? err.message : '保存分类失败', state: 'error' }),
  });

  const deleteCatMutation = useMutation({
    mutationFn: (id: number) => deleteProcessCategory(id),
    onSuccess: () => {
      toast({ message: '分类已删除', state: 'success' });
      if (selectedCategoryId !== null) setSelectedCategoryId(null);
      void queryClient.invalidateQueries({ queryKey: ['workflow', 'categories'] });
    },
    onError: (err) => toast({ message: err instanceof Error ? err.message : '删除分类失败', state: 'error' }),
  });

  const deployMutation = useMutation({
    mutationFn: (id: string) => deployProcessDefinitionById(id),
    onSuccess: () => {
      toast({ message: '流程已发布上线', state: 'success' });
      void defsQuery.refetch();
    },
    onError: (err) => toast({ message: err instanceof Error ? err.message : '发布失败', state: 'error' }),
  });

  const deleteDefMutation = useMutation({
    mutationFn: (id: string) => deleteProcessDefinitionById(id),
    onSuccess: () => {
      toast({ message: '流程定义已删除', state: 'success' });
      void defsQuery.refetch();
    },
    onError: (err) => toast({ message: err instanceof Error ? err.message : '删除失败', state: 'error' }),
  });

  const archiveDefMutation = useMutation({
    mutationFn: (id: string) => archiveWorkflowDefinitions([id], '流程治理页手动归档'),
    onSuccess: () => {
      toast({ message: '流程已归档', state: 'success' });
      void defsQuery.refetch();
    },
    onError: (err) => toast({ message: err instanceof Error ? err.message : '归档失败', state: 'error' }),
  });

  const restoreArchiveMutation = useMutation({
    mutationFn: (id: string) => restoreArchivedDefinitions([id]),
    onSuccess: () => {
      toast({ message: '已恢复至流程列表', state: 'success' });
      void archivedQuery.refetch();
      void defsQuery.refetch();
    },
    onError: (err) => toast({ message: err instanceof Error ? err.message : '恢复失败', state: 'error' }),
  });

  const rollbackMutation = useMutation({
    mutationFn: (targetVersionId: string) =>
      rollbackWorkflowVersion({
        workflowId: govTarget!.definitionId,
        targetVersionId,
        reason: '流程治理抽屉手动回滚',
      }),
    onSuccess: () => {
      toast({ message: '版本回滚成功', state: 'success' });
      void versionsQuery.refetch();
      void defsQuery.refetch();
    },
    onError: (err) => toast({ message: err instanceof Error ? err.message : '回滚失败', state: 'error' }),
  });

  const handleCompare = async () => {
    if (!compareFromId || !compareToId) {
      toast({ message: '请选择两个版本进行对比', state: 'warning' });
      return;
    }
    try {
      const res = await compareWorkflowVersions(compareFromId, compareToId);
      setComparison(res);
    } catch (err) {
      toast({ message: err instanceof Error ? err.message : '版本对比失败', state: 'error' });
    }
  };

  const handleAnalyzeHotUpdate = async () => {
    if (!govTarget) return;
    try {
      const res = await analyzeWorkflowHotUpdate({
        processKey: govTarget.processKey,
        fromVersion: Number(hotFromVer) || 1,
        toVersion: Number(hotToVer) || govTarget.version || 2,
        migrationMode: hotMode,
      });
      setHotAnalysis(res);
    } catch (err) {
      toast({ message: err instanceof Error ? err.message : '热迁移影响分析失败', state: 'error' });
    }
  };

  const handleExecuteHotUpdate = async () => {
    if (!govTarget) return;
    try {
      const prep = await prepareWorkflowHotUpdate({
        processKey: govTarget.processKey,
        fromVersion: Number(hotFromVer) || 1,
        toVersion: Number(hotToVer) || govTarget.version || 2,
        migrationMode: hotMode,
      });
      const res = await executeWorkflowHotUpdate({
        processKey: govTarget.processKey,
        fromVersion: Number(hotFromVer) || 1,
        toVersion: Number(hotToVer) || govTarget.version || 2,
        migrationMode: hotMode,
        confirmToken: prep.confirmToken,
      });
      setHotAnalysis(res);
      toast({
        message: `热迁移完成：成功 ${res.migratedCount} / 跳过 ${res.skippedCount} / 失败 ${res.failedCount}`,
        state: res.failedCount > 0 ? 'warning' : 'success',
      });
      void hotHistoryQuery.refetch();
    } catch (err) {
      toast({ message: err instanceof Error ? err.message : '执行热迁移失败', state: 'error' });
    }
  };

  const handleExport = async (def: ProcessDefinitionItem) => {
    try {
      const blob = await exportWorkflowDefinitionFile(def.definitionId);
      const url = URL.createObjectURL(blob);
      const a = document.createElement('a');
      a.href = url;
      a.download = `${def.processKey}-v${def.version || 1}.json`;
      a.click();
      URL.revokeObjectURL(url);
    } catch (err) {
      toast({ message: err instanceof Error ? err.message : '导出失败', state: 'error' });
    }
  };

  const handleImportFile = async (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    e.target.value = '';
    if (!file) return;
    try {
      await importWorkflowDefinitionFile(file, 'RENAME');
      toast({ message: '流程定义导入成功', state: 'success' });
      void defsQuery.refetch();
    } catch (err) {
      toast({ message: err instanceof Error ? err.message : '导入失败', state: 'error' });
    }
  };

  const openCategoryDialog = (cat?: ProcessCategoryItem) => {
    setEditingCat(cat ?? null);
    setCatName(cat?.categoryName ?? '');
    setCatCode(cat?.categoryCode ?? '');
    setCatSort(String(cat?.sortOrder ?? 10));
    setCatDialogOpen(true);
  };

  const columns = React.useMemo<CrmTableColumn<ProcessDefinitionItem>[]>(
    () => [
      {
        key: 'processName',
        title: '流程名称 / 编码',
        width: 240,
        pinned: 'left',
        render: (row) => (
          <div className="min-w-0">
            <div className="truncate font-medium text-foreground">{row.processName}</div>
            <div className="truncate text-[11px] text-slate-400">{row.processKey}</div>
          </div>
        ),
      },
      {
        key: 'version',
        title: '版本',
        width: 80,
        render: (row) => <Badge tone="neutral">v{row.version ?? 1}</Badge>,
      },
      {
        key: 'status',
        title: '状态',
        width: 96,
        render: (row) => (
          <Badge tone={row.status === 'PUBLISHED' || row.status === 'DEPLOYED' ? 'success' : 'warning'} dot>
            {row.status === 'PUBLISHED' || row.status === 'DEPLOYED' ? '已发布' : '草稿'}
          </Badge>
        ),
      },
      {
        key: 'category',
        title: '分类',
        width: 120,
        render: (row) => (
          <span className="text-xs text-slate-600">
            {labelOf(row.category, WORKFLOW_CATEGORY_LABELS, '-')}
          </span>
        ),
      },
      {
        key: 'updateTime',
        title: '更新时间',
        width: 150,
        render: (row) => (
          <span className="text-xs text-muted-foreground tabular-nums">
            {(row.updateTime || row.createTime || '-').slice(0, 16)}
          </span>
        ),
      },
      {
        key: 'actions',
        title: '治理操作',
        width: 280,
        pinned: 'right',
        resizable: false,
        align: 'right',
        render: (row) => (
          <div className="flex items-center justify-end gap-1">
            <Button
              variant="ghost"
              size="xs"
              onClick={() => navigate(`/workflow/designer?definitionId=${encodeURIComponent(row.definitionId)}`)}
            >
              <IconEdit className="size-3" stroke={1.75} />
              <span>设计</span>
            </Button>
            <Button
              variant="ghost"
              size="xs"
              disabled={deployMutation.isPending}
              onClick={() => deployMutation.mutate(row.definitionId)}
            >
              <IconRocket className="size-3" stroke={1.75} />
              <span>发布</span>
            </Button>
            <Button
              variant="ghost"
              size="xs"
              onClick={() => {
                setGovTarget(row);
                setComparison(null);
                setHotAnalysis(null);
                setHotFromVer(String(Math.max(1, (row.version ?? 1) - 1)));
                setHotToVer(String(row.version ?? 1));
              }}
            >
              <IconHistory className="size-3" stroke={1.75} />
              <span>版本/热迁移</span>
            </Button>
            <Button variant="ghost" size="icon-xs" title="导出流程配置" onClick={() => void handleExport(row)}>
              <IconDownload className="size-3.5" stroke={1.75} />
            </Button>
            <Button
              variant="ghost"
              size="icon-xs"
              title="归档"
              onClick={() => archiveDefMutation.mutate(row.definitionId)}
            >
              <IconArchive className="size-3.5" stroke={1.75} />
            </Button>
            <Button
              variant="ghost"
              size="icon-xs"
              title="删除"
              onClick={() => deleteDefMutation.mutate(row.definitionId)}
            >
              <IconTrash className="size-3.5 text-rose-500" stroke={1.75} />
            </Button>
          </div>
        ),
      },
    ],
    [],
  );

  const archivedList = archivedQuery.data?.items ?? archivedQuery.data?.records ?? [];
  const allDefs = defsQuery.data?.items ?? [];
  const publishedCount = React.useMemo(
    () => allDefs.filter((d) => d.status === 'PUBLISHED' || d.status === 'DEPLOYED').length,
    [allDefs],
  );
  const draftCount = Math.max(0, allDefs.length - publishedCount);
  const kpiItems: KpiStatItem[] = React.useMemo(
    () => [
      {
        id: 'total-defs',
        label: '流程定义总数',
        value: defsQuery.data?.total ?? allDefs.length,
        unit: '条',
        tone: 'info',
        hint: `当前列表展示 ${filteredDefs.length} 条流程`,
        icon: <IconGitBranch className="size-4" stroke={1.75} />,
      },
      {
        id: 'published-defs',
        label: '已发布上线',
        value: publishedCount,
        unit: '条',
        tone: 'success',
        hint: '员工可在发起大厅直接使用',
        icon: <IconCircleCheck className="size-4" stroke={1.75} />,
      },
      {
        id: 'draft-defs',
        label: '草稿编排中',
        value: draftCount,
        unit: '条',
        tone: 'warning',
        hint: '保存后发布即可生效',
        icon: <IconClock className="size-4" stroke={1.75} />,
      },
      {
        id: 'category-count',
        label: '流程分类数',
        value: (categoriesQuery.data ?? []).length,
        unit: '类',
        tone: 'default',
        hint: '统一联动模板与发起大厅',
        icon: <IconFolder className="size-4" stroke={1.75} />,
      },
    ],
    [defsQuery.data?.total, allDefs.length, filteredDefs.length, publishedCount, draftCount, categoriesQuery.data],
  );

  return (
    <div className="flex h-full min-h-0 flex-col">
      <PageHeader
        title="流程定义与治理"
        subtitle="按分类管理审批流版本、一键发布上线与在途实例热迁移"
        badge={<Badge tone="info">共 {defsQuery.data?.total ?? 0} 条</Badge>}
        actions={
          <>
            <label className="t-raise t-raise-outline inline-flex h-8 cursor-pointer items-center gap-1.5 rounded-[6px] border border-border bg-card px-3 text-[13px] font-medium text-foreground hover:bg-muted">
              <IconUpload className="size-3.5" stroke={1.75} />
              <span>导入流程</span>
              <input type="file" accept=".json" className="hidden" onChange={handleImportFile} />
            </label>
            <Button variant="outline" size="default" onClick={() => setArchiveOpen(true)}>
              <IconArchive className="size-3.5" stroke={1.75} />
              <span>归档库</span>
            </Button>
            <Button variant="outline" size="default" onClick={() => void defsQuery.refetch()}>
              <IconRefresh className="size-3.5" stroke={1.75} />
              <span>刷新</span>
            </Button>
            <Button size="default" onClick={() => navigate('/workflow/designer')}>
              <IconPlus className="size-3.5" stroke={2} />
              <span>新建流程</span>
            </Button>
          </>
        }
        filterBar={
          <>
            <div className="relative w-64">
              <IconSearch
                className="pointer-events-none absolute left-2.5 top-1/2 size-3.5 -translate-y-1/2 text-slate-400"
                stroke={1.75}
              />
              <Input
                value={keyword}
                onChange={(e) => {
                  setKeyword(e.target.value);
                  setPageNum(1);
                }}
                placeholder="搜索流程名称、流程编码…"
                className="pl-8"
              />
            </div>

            <SegmentedControl<'TABLE' | 'GALLERY'>
              size="sm"
              value={viewMode}
              onChange={setViewMode}
              options={[
                { value: 'TABLE', label: '高密列表', icon: <IconList className="size-3.5" stroke={1.8} /> },
                { value: 'GALLERY', label: '卡片画廊', icon: <IconLayoutGrid className="size-3.5" stroke={1.8} /> },
              ]}
            />
          </>
        }
      />

      <div className="flex min-h-0 flex-1 flex-col gap-4 overflow-y-auto p-5">
        <KpiBoard items={kpiItems} />

        <div className="grid min-h-0 flex-1 grid-cols-1 gap-4 lg:grid-cols-12">
          {/* 左侧极简流程分类目录 */}
          <div className="flex min-h-0 flex-col rounded-[18px] bg-[#F0F0F0] p-1.5 lg:col-span-3 dark:bg-[#161618]">
            <div className="flex items-center justify-between px-2.5 pb-1.5 pt-1">
              <span className="text-xs font-medium text-foreground">流程分类</span>
              <Button variant="ghost" size="xs" onClick={() => openCategoryDialog()}>
                <IconFolderPlus className="size-3.5" stroke={1.75} />
                <span>新增</span>
              </Button>
            </div>
            <div className="flex-1 space-y-0.5 overflow-y-auto rounded-[13px] border border-[#E5E5E5] bg-card p-1.5 text-xs dark:border-[#2A2A2E]">
              <button
                type="button"
                onClick={() => setSelectedCategoryId(null)}
                className={cn(
                  'flex w-full cursor-pointer items-center justify-between rounded-[8px] px-2.5 py-2 text-left font-medium transition-colors',
                  selectedCategoryId === null
                    ? 'bg-black/[0.055] text-foreground dark:bg-white/[0.08]'
                    : 'text-[#525252] hover:bg-black/[0.03] dark:text-[#A1A1AA]',
                )}
              >
                <span>全部分类</span>
                <Badge tone="neutral">{defsQuery.data?.total ?? 0}</Badge>
              </button>
              {(categoriesQuery.data ?? []).map((cat) => (
                <div
                  key={cat.categoryId}
                  className={cn(
                    'group flex items-center justify-between rounded-[8px] px-2.5 py-1.5 transition-colors',
                    selectedCategoryId === cat.categoryId
                      ? 'bg-black/[0.055] text-foreground dark:bg-white/[0.08]'
                      : 'text-[#525252] hover:bg-black/[0.03] dark:text-[#A1A1AA]',
                  )}
                >
                  <button
                    type="button"
                    onClick={() => setSelectedCategoryId(cat.categoryId)}
                    className="min-w-0 flex-1 cursor-pointer truncate text-left font-medium"
                  >
                    {cat.categoryName}
                  </button>
                  <div className="flex shrink-0 items-center gap-0.5 opacity-0 transition-opacity group-hover:opacity-100">
                    <Button variant="ghost" size="icon-xs" onClick={() => openCategoryDialog(cat)}>
                      <IconEdit className="size-3" stroke={1.75} />
                    </Button>
                    <Button variant="ghost" size="icon-xs" onClick={() => deleteCatMutation.mutate(cat.categoryId)}>
                      <IconTrash className="size-3 text-[#E5484D]" stroke={1.75} />
                    </Button>
                  </div>
                </div>
              ))}
            </div>
          </div>

          {/* 右侧流程定义列表 / 卡片画廊 */}
          <div className="flex min-h-0 flex-col lg:col-span-9">
            {viewMode === 'GALLERY' ? (
              <div className="flex min-h-0 flex-1 flex-col gap-3">
                {defsQuery.isLoading ? (
                  <div className="grid grid-cols-1 gap-3 sm:grid-cols-2 xl:grid-cols-3">
                    {Array.from({ length: 6 }).map((_, idx) => (
                      <Skeleton key={idx} className="h-[164px] rounded-[16px]" />
                    ))}
                  </div>
                ) : (
                  <div className="grid grid-cols-1 gap-3 sm:grid-cols-2 xl:grid-cols-3">
                    {filteredDefs.map((row) => {
                      const published = row.status === 'PUBLISHED' || row.status === 'DEPLOYED';
                      return (
                        <div
                          key={row.definitionId}
                          onClick={() => navigate(`/workflow/designer?definitionId=${encodeURIComponent(row.definitionId)}`)}
                          className="group cursor-pointer rounded-[18px] bg-[#F0F0F0] p-1 transition-colors hover:bg-[#E8E8E8] dark:bg-[#161618]"
                        >
                          <div className="rounded-[14px] border border-[#E5E5E5] bg-card p-3.5 shadow-[0_1px_2px_rgba(0,0,0,0.04)] dark:border-[#2A2A2E]">
                            <div className="flex items-start justify-between gap-2">
                              <GlassFolder tone={published ? 'indigo' : 'amber'} badge={`v${row.version ?? 1}`} />
                              <Badge tone={published ? 'success' : 'warning'} dot>
                                {published ? '已发布' : '草稿'}
                              </Badge>
                            </div>
                            <div className="mt-2.5 min-w-0">
                              <div className="truncate text-[13.5px] font-medium text-foreground">
                                {row.processName}
                              </div>
                              <div className="mt-0.5 flex items-center justify-between text-[11.5px] text-muted-foreground">
                                <span className="truncate font-mono">{row.processKey}</span>
                                <span>{labelOf(row.category, WORKFLOW_CATEGORY_LABELS, '通用流程')}</span>
                              </div>
                            </div>
                            <div
                              className="mt-3 flex items-center justify-between gap-1 border-t border-border pt-2"
                              onClick={(e) => e.stopPropagation()}
                            >
                              <Button
                                variant="ghost"
                                size="xs"
                                onClick={() => navigate(`/workflow/designer?definitionId=${encodeURIComponent(row.definitionId)}`)}
                              >
                                <IconEdit className="size-3" stroke={1.75} />
                                <span>设计</span>
                              </Button>
                              <Button
                                variant="ghost"
                                size="xs"
                                disabled={deployMutation.isPending}
                                onClick={() => deployMutation.mutate(row.definitionId)}
                              >
                                <IconRocket className="size-3" stroke={1.75} />
                                <span>发布</span>
                              </Button>
                              <Button
                                variant="ghost"
                                size="xs"
                                onClick={() => {
                                  setGovTarget(row);
                                  setComparison(null);
                                  setHotAnalysis(null);
                                  setHotFromVer(String(Math.max(1, (row.version ?? 1) - 1)));
                                  setHotToVer(String(row.version ?? 1));
                                }}
                              >
                                <IconHistory className="size-3" stroke={1.75} />
                                <span>版本</span>
                              </Button>
                            </div>
                          </div>
                        </div>
                      );
                    })}
                  </div>
                )}
                <div className="rounded-[14px] bg-[#F0F0F0] p-1 dark:bg-[#161618]">
                  <Pagination
                    pageNum={defsQuery.data?.pageNum ?? pageNum}
                    pageSize={defsQuery.data?.pageSize ?? pageSize}
                    total={defsQuery.data?.total ?? 0}
                    onPageChange={setPageNum}
                    onPageSizeChange={(s) => {
                      setPageSize(s);
                      setPageNum(1);
                    }}
                    className="border-t-0"
                  />
                </div>
              </div>
            ) : (
              <CrmTable
                trayTitle={`流程定义清单（${filteredDefs.length} / ${defsQuery.data?.total ?? 0}）`}
                columns={columns}
                data={filteredDefs}
                rowKey={(row) => row.definitionId}
                loading={defsQuery.isLoading}
                footer={
                  <Pagination
                    pageNum={defsQuery.data?.pageNum ?? pageNum}
                    pageSize={defsQuery.data?.pageSize ?? pageSize}
                    total={defsQuery.data?.total ?? 0}
                    onPageChange={setPageNum}
                    onPageSizeChange={(s) => {
                      setPageSize(s);
                      setPageNum(1);
                    }}
                    className="border-t-0 px-2.5 pt-2 pb-1"
                  />
                }
              />
            )}
          </div>
        </div>
      </div>

      {/* 分类新增/编辑弹窗 */}
      <Dialog open={catDialogOpen} onOpenChange={setCatDialogOpen}>
        <DialogContent>
          <DialogHeader>
            <DialogTitle>{editingCat ? '编辑流程分类' : '新增流程分类'}</DialogTitle>
            <DialogDescription>统一维护全系统流程定义、模板与发起大厅的分类树。</DialogDescription>
          </DialogHeader>
          <div className="space-y-3 text-xs">
            <div className="space-y-1">
              <label className="font-medium text-muted-foreground">分类名称 *</label>
              <Input value={catName} onChange={(e) => setCatName(e.target.value)} placeholder="如：行政办公" />
            </div>
            <div className="space-y-1">
              <label className="font-medium text-muted-foreground">分类编码 *</label>
              <Input value={catCode} onChange={(e) => setCatCode(e.target.value)} placeholder="如：admin_office" />
            </div>
            <div className="space-y-1">
              <label className="font-medium text-muted-foreground">排序值</label>
              <Input type="number" value={catSort} onChange={(e) => setCatSort(e.target.value)} />
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" onClick={() => setCatDialogOpen(false)}>
              取消
            </Button>
            <Button disabled={saveCatMutation.isPending} onClick={() => saveCatMutation.mutate()}>
              保存
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* 版本历史、对比回滚 & 热迁移治理抽屉 */}
      <Sheet open={govTarget !== null} onOpenChange={(o) => !o && setGovTarget(null)}>
        <SheetContent side="right" size="lg" className="p-0">
          {govTarget ? (
            <>
              <SheetHeader>
                <SheetTitle>{govTarget.processName} — 版本与热迁移治理</SheetTitle>
                <SheetDescription>
                  流程编码：{govTarget.processKey} · 当前版本 v{govTarget.version ?? 1}
                </SheetDescription>
              </SheetHeader>

              <div className="min-h-0 flex-1 overflow-y-auto p-5">
                <Tabs defaultValue="versions">
                  <TabsList className="mb-4">
                    <TabsTrigger value="versions">版本历史与对比回滚</TabsTrigger>
                    <TabsTrigger value="hot-update">运行实例热迁移</TabsTrigger>
                  </TabsList>

                  <TabsContent value="versions" className="space-y-4">
                    <div className="flex flex-wrap items-center gap-2 rounded-[8px] border border-border bg-slate-50/70 p-3 text-xs">
                      <Select
                        value={compareFromId}
                        onValueChange={(v) => setCompareFromId(v ?? '')}
                      >
                        <SelectTrigger className="w-36">
                          <SelectValue placeholder="选择基准版本" />
                        </SelectTrigger>
                        <SelectContent>
                          {(versionsQuery.data ?? []).map((v) => (
                            <SelectItem key={v.id} value={v.id}>
                              v{v.versionNumber}
                            </SelectItem>
                          ))}
                        </SelectContent>
                      </Select>
                      <span>对比</span>
                      <Select
                        value={compareToId}
                        onValueChange={(v) => setCompareToId(v ?? '')}
                      >
                        <SelectTrigger className="w-36">
                          <SelectValue placeholder="选择目标版本" />
                        </SelectTrigger>
                        <SelectContent>
                          {(versionsQuery.data ?? []).map((v) => (
                            <SelectItem key={v.id} value={v.id}>
                              v{v.versionNumber}
                            </SelectItem>
                          ))}
                        </SelectContent>
                      </Select>
                      <Button size="xs" variant="outline" onClick={() => void handleCompare()}>
                        执行差异对比
                      </Button>
                    </div>

                    {comparison ? (
                      <div className="rounded-[8px] border border-border bg-card p-3 text-xs space-y-1.5">
                        <div className="font-semibold text-foreground">
                          差异摘要（v{comparison.fromVersion} → v{comparison.toVersion}）
                        </div>
                        <div className="flex flex-wrap gap-2">
                          <Badge tone="success">新增节点 {comparison.addedNodes?.length ?? 0}</Badge>
                          <Badge tone="danger">删除节点 {comparison.removedNodes?.length ?? 0}</Badge>
                          <Badge tone="warning">变更节点 {comparison.modifiedNodes?.length ?? 0}</Badge>
                          <Badge tone="info">新增连线 {comparison.addedEdges?.length ?? 0}</Badge>
                        </div>
                      </div>
                    ) : null}

                    <div className="space-y-2">
                      {(versionsQuery.data ?? []).map((v) => (
                        <div
                          key={v.id}
                          className="flex items-center justify-between gap-2 rounded-[8px] border border-border bg-card px-3.5 py-2.5 text-xs"
                        >
                          <div>
                            <div className="flex items-center gap-1.5 font-semibold text-foreground">
                              <span>v{v.versionNumber}</span>
                              {v.isRollback ? <Badge tone="warning">回滚版本</Badge> : null}
                              {v.changeType ? (
                                <Badge tone="neutral">{labelOf(v.changeType, WORKFLOW_STATUS_LABELS)}</Badge>
                              ) : null}
                            </div>
                            <div className="mt-0.5 text-[11px] text-muted-foreground">
                              {v.changeLog || '常规保存'} · {v.createdByName || v.createdBy || '-'} ·{' '}
                              {v.createdAt?.slice(0, 16) || '-'}
                            </div>
                          </div>
                          <Button
                            size="xs"
                            variant="outline"
                            disabled={rollbackMutation.isPending}
                            onClick={() => rollbackMutation.mutate(v.id)}
                          >
                            回滚至此版
                          </Button>
                        </div>
                      ))}
                    </div>
                  </TabsContent>

                  <TabsContent value="hot-update" className="space-y-4 text-xs">
                    <div className="grid grid-cols-1 gap-2.5 rounded-[8px] border border-border bg-slate-50/70 p-3.5 sm:grid-cols-3">
                      <div className="space-y-1">
                        <label className="font-medium text-muted-foreground">源版本号</label>
                        <Input
                          type="number"
                          value={hotFromVer}
                          onChange={(e) => setHotFromVer(e.target.value)}
                        />
                      </div>
                      <div className="space-y-1">
                        <label className="font-medium text-muted-foreground">目标版本号</label>
                        <Input
                          type="number"
                          value={hotToVer}
                          onChange={(e) => setHotToVer(e.target.value)}
                        />
                      </div>
                      <div className="space-y-1">
                        <label className="font-medium text-muted-foreground">迁移策略</label>
                        <Select
                          value={hotMode}
                          onValueChange={(v) => {
                            if (v) {
                              setHotMode(
                                v as 'COMPATIBLE_ONLY' | 'FORCE_MIGRATE' | 'SKIP_INCOMPATIBLE',
                              );
                            }
                          }}
                        >
                          <SelectTrigger className="w-full">
                            <SelectValue />
                          </SelectTrigger>
                          <SelectContent>
                            <SelectItem value="COMPATIBLE_ONLY">仅迁移兼容节点</SelectItem>
                            <SelectItem value="SKIP_INCOMPATIBLE">跳过不兼容实例</SelectItem>
                            <SelectItem value="FORCE_MIGRATE">强制迁移</SelectItem>
                          </SelectContent>
                        </Select>
                      </div>
                      <div className="flex items-center gap-2 sm:col-span-3">
                        <Button size="sm" variant="outline" onClick={() => void handleAnalyzeHotUpdate()}>
                          影响预检分析
                        </Button>
                        <Button size="sm" onClick={() => void handleExecuteHotUpdate()}>
                          <IconFlame className="size-3.5" stroke={1.75} />
                          <span>执行热迁移</span>
                        </Button>
                      </div>
                    </div>

                    {hotAnalysis ? (
                      <div className="rounded-[8px] border border-border bg-card p-3 space-y-2">
                        <div className="font-semibold text-foreground">
                          分析/执行结果：{hotAnalysis.message || (hotAnalysis.success ? '通过' : '存在风险')}
                        </div>
                        <div className="flex flex-wrap gap-2">
                          <Badge tone="neutral">受影响实例 {hotAnalysis.totalInstances}</Badge>
                          <Badge tone="success">已迁移 {hotAnalysis.migratedCount}</Badge>
                          <Badge tone="warning">跳过 {hotAnalysis.skippedCount}</Badge>
                          <Badge tone="danger">失败 {hotAnalysis.failedCount}</Badge>
                        </div>
                      </div>
                    ) : null}

                    <div className="space-y-2">
                      <div className="font-semibold text-foreground">历史热迁移记录</div>
                      {(hotHistoryQuery.data ?? []).length === 0 ? (
                        <div className="py-4 text-center text-muted-foreground">暂无热迁移记录</div>
                      ) : (
                        (hotHistoryQuery.data ?? []).map((h) => (
                          <div
                            key={h.id}
                            className="flex items-center justify-between rounded-[6px] border border-border bg-card px-3 py-2"
                          >
                            <span>
                              v{h.fromVersion} → v{h.toVersion}（{labelOf(h.migrationMode, WORKFLOW_STATUS_LABELS)}）
                            </span>
                            <span className="text-muted-foreground tabular-nums">
                              成功 {h.migratedCount}/{h.totalInstances} · {h.executedAt?.slice(0, 16) || '-'}
                            </span>
                          </div>
                        ))
                      )}
                    </div>
                  </TabsContent>
                </Tabs>
              </div>
            </>
          ) : null}
        </SheetContent>
      </Sheet>

      {/* 归档库抽屉 */}
      <Sheet open={archiveOpen} onOpenChange={setArchiveOpen}>
        <SheetContent side="right" size="md">
          <SheetHeader>
            <SheetTitle>已归档流程定义</SheetTitle>
            <SheetDescription>归档流程不再展示于发起大厅，可按需一键恢复。</SheetDescription>
          </SheetHeader>
          <div className="flex-1 space-y-2 overflow-y-auto px-5 py-4 text-xs">
            {archivedList.length === 0 ? (
              <div className="py-10 text-center text-muted-foreground">暂无归档记录</div>
            ) : (
              archivedList.map((item, idx) => {
                const id = item.workflowId || item.definitionId || item.id || String(idx);
                return (
                  <div
                    key={id}
                    className="flex items-center justify-between rounded-[8px] border border-border bg-card px-3 py-2.5"
                  >
                    <div>
                      <div className="font-medium text-foreground">{item.processName || id}</div>
                      <div className="text-[11px] text-muted-foreground">
                        {item.processKey} · {item.archivedAt?.slice(0, 16) || '-'}
                      </div>
                    </div>
                    <Button
                      size="xs"
                      variant="outline"
                      disabled={restoreArchiveMutation.isPending}
                      onClick={() => restoreArchiveMutation.mutate(id)}
                    >
                      <IconRestore className="size-3" stroke={1.75} />
                      <span>恢复</span>
                    </Button>
                  </div>
                );
              })
            )}
          </div>
        </SheetContent>
      </Sheet>
    </div>
  );
}

export default ProcessManagePage;
