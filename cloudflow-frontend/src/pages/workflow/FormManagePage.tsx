import * as React from 'react';
import { useNavigate } from 'react-router-dom';
import { useMutation, useQuery } from '@tanstack/react-query';
import {
  IconAlertTriangle,
  IconArrowLeft,
  IconCircleCheck,
  IconClock,
  IconDeviceFloppy,
  IconEdit,
  IconFileDescription,
  IconGitMerge,
  IconHistory,
  IconLayoutGrid,
  IconList,
  IconPlus,
  IconRefresh,
  IconSearch,
} from '@tabler/icons-react';
import {
  compareFormVersions,
  getFormDefinitionById,
  listFormDefinitions,
  listFormVersions,
  rollbackFormVersion,
  saveFormDefinitionData,
  type FormDefinitionItem,
  type FormVersionDiffResult,
} from '@/services/workflow/forms';
import type { FormSchemaFieldNode } from '@/services/workflow/approvals';
import { PageHeader } from '@/components/patterns/page-header/PageHeader';
import { CrmTable, type CrmTableColumn } from '@/components/ui/crm-table';
import { Pagination } from '@/components/ui/pagination';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Badge, type BadgeTone } from '@/components/ui/badge';
import { KpiBoard, type KpiStatItem } from '@/components/ui/kpi-board';
import { SegmentedControl } from '@/components/ui/segmented-control';
import { GlassFolder, type GlassFolderTone } from '@/components/ui/glass-folder';
import { Empty, EmptyDescription, EmptyIcon, EmptyTitle } from '@/components/ui/empty';
import { Skeleton } from '@/components/ui/skeleton';
import {
  Sheet,
  SheetContent,
  SheetDescription,
  SheetHeader,
  SheetTitle,
} from '@/components/ui/sheet';
import { toast } from '@/components/ui/toast';
import { COMMON_STATUS_LABELS, labelOf } from '@/lib/enum-labels';
import { FormDesignerCanvas } from './_components/FormDesignerCanvas';
import { extractSchemaFields } from './_components/FormSchemaRenderer';

type FormStatusBucket = 'ALL' | 'ACTIVE' | 'PENDING' | 'FAILED';

function resolveFormStatusMeta(raw?: string): {
  label: string;
  tone: BadgeTone;
  folderTone: GlassFolderTone;
  bucket: Exclude<FormStatusBucket, 'ALL'>;
} {
  const code = (raw || 'PUBLISHED').toUpperCase();
  if (code === 'ACTIVE' || code === 'PUBLISHED' || code === 'SUCCESS' || code === '1' || code === 'ENABLED') {
    return {
      label: code === 'SUCCESS' ? '校验通过' : labelOf(code, COMMON_STATUS_LABELS, '已发布'),
      tone: 'success',
      folderTone: 'emerald',
      bucket: 'ACTIVE',
    };
  }
  if (code === 'COMPLETED') {
    return {
      label: '已完成配置',
      tone: 'info',
      folderTone: 'blue',
      bucket: 'ACTIVE',
    };
  }
  if (code === 'FAILED' || code === 'ERROR' || code === 'DISABLED') {
    return {
      label: code === 'FAILED' ? '发布异常' : labelOf(code, COMMON_STATUS_LABELS, '异常'),
      tone: 'danger',
      folderTone: 'rose',
      bucket: 'FAILED',
    };
  }
  if (code === 'PENDING' || code === 'DRAFT') {
    return {
      label: code === 'PENDING' ? '待发布' : '草稿',
      tone: 'warning',
      folderTone: 'amber',
      bucket: 'PENDING',
    };
  }
  return {
    label: labelOf(code, COMMON_STATUS_LABELS, '已配置'),
    tone: 'purple',
    folderTone: 'indigo',
    bucket: 'PENDING',
  };
}

export function FormManagePage() {
  const navigate = useNavigate();

  const [mode, setMode] = React.useState<'LIST' | 'DESIGN'>('LIST');
  const [viewMode, setViewMode] = React.useState<'GALLERY' | 'TABLE'>('TABLE');
  const [statusFilter, setStatusFilter] = React.useState<FormStatusBucket>('ALL');
  const [keyword, setKeyword] = React.useState('');
  const [pageNum, setPageNum] = React.useState(1);
  const [pageSize, setPageSize] = React.useState(20);

  // 表单设计态状态
  const [editingFormId, setEditingFormId] = React.useState<string | undefined>(undefined);
  const [formName, setFormName] = React.useState('');
  const [formKey, setFormKey] = React.useState('');
  const [versionLock, setVersionLock] = React.useState<number | undefined>(undefined);
  const [fields, setFields] = React.useState<FormSchemaFieldNode[]>([]);

  // 表单版本历史抽屉
  const [versionTarget, setVersionTarget] = React.useState<FormDefinitionItem | null>(null);
  const [compareFrom, setCompareFrom] = React.useState<number>(1);
  const [compareTo, setCompareTo] = React.useState<number>(2);
  const [diffResult, setDiffResult] = React.useState<FormVersionDiffResult | null>(null);

  const listQuery = useQuery({
    queryKey: ['workflow', 'forms', keyword, pageNum, pageSize],
    queryFn: () =>
      listFormDefinitions({
        pageNum,
        pageSize,
        keyword: keyword.trim() || undefined,
      }),
    placeholderData: (prev) => prev,
  });

  const versionsQuery = useQuery({
    queryKey: ['workflow', 'form-versions', versionTarget?.formId],
    queryFn: () => listFormVersions(versionTarget!.formId, { pageNum: 1, pageSize: 30 }),
    enabled: Boolean(versionTarget?.formId),
  });

  const pageItems = listQuery.data?.items ?? [];
  const totalCount = listQuery.data?.total ?? pageItems.length;

  const statusStats = React.useMemo(() => {
    let active = 0;
    let pending = 0;
    let failed = 0;
    for (const item of pageItems) {
      const b = resolveFormStatusMeta(item.status).bucket;
      if (b === 'ACTIVE') active += 1;
      else if (b === 'FAILED') failed += 1;
      else pending += 1;
    }
    return { active, pending, failed };
  }, [pageItems]);

  const filteredItems = React.useMemo(() => {
    if (statusFilter === 'ALL') return pageItems;
    return pageItems.filter((item) => resolveFormStatusMeta(item.status).bucket === statusFilter);
  }, [pageItems, statusFilter]);

  const kpis: KpiStatItem[] = React.useMemo(
    () => [
      {
        id: 'total',
        label: '表单资产总数',
        value: totalCount,
        unit: '套',
        tone: 'info',
        hint: `当前页已加载 ${pageItems.length} 套业务表单`,
        icon: <IconFileDescription className="size-4" stroke={1.75} />,
        onClick: () => setStatusFilter('ALL'),
      },
      {
        id: 'active',
        label: '已启用 / 校验正常',
        value: statusStats.active,
        unit: '套',
        tone: 'success',
        hint: '可直接关联流程发布上线',
        icon: <IconCircleCheck className="size-4" stroke={1.75} />,
        onClick: () => setStatusFilter('ACTIVE'),
      },
      {
        id: 'pending',
        label: '待发布 / 草稿态',
        value: statusStats.pending,
        unit: '套',
        tone: 'warning',
        hint: '等待完成字段配置与发布',
        icon: <IconClock className="size-4" stroke={1.75} />,
        onClick: () => setStatusFilter('PENDING'),
      },
      {
        id: 'failed',
        label: '发布异常需排查',
        value: statusStats.failed,
        unit: '套',
        tone: statusStats.failed > 0 ? 'danger' : 'default',
        hint: statusStats.failed > 0 ? '点击快速定位异常表单' : '当前无异常表单',
        icon: <IconAlertTriangle className="size-4" stroke={1.75} />,
        onClick: () => setStatusFilter('FAILED'),
      },
    ],
    [totalCount, pageItems.length, statusStats],
  );

  const openDesigner = async (form?: FormDefinitionItem) => {
    if (!form) {
      setEditingFormId(undefined);
      setFormName('新建业务表单');
      setFormKey(`form_${Date.now().toString(36)}`);
      setVersionLock(undefined);
      setFields([
        { id: 'reason', label: '申请事由', type: 'textarea', required: true, span: 24 },
      ]);
      setMode('DESIGN');
      return;
    }
    try {
      const detail = await getFormDefinitionById(form.formId);
      setEditingFormId(detail.formId);
      setFormName(detail.formName);
      setFormKey(detail.formKey || detail.formId);
      setVersionLock(detail.versionLock);
      setFields(extractSchemaFields(detail.formSchema));
      setMode('DESIGN');
    } catch (err) {
      toast({ message: err instanceof Error ? err.message : '加载表单详情失败', state: 'error' });
    }
  };

  const saveFormMutation = useMutation({
    mutationFn: () => {
      if (!formName.trim()) throw new Error('请输入表单名称');
      return saveFormDefinitionData({
        formId: editingFormId,
        formName: formName.trim(),
        formKey: formKey.trim() || undefined,
        formSchema: JSON.stringify({ version: 1, fields }),
        status: 'PUBLISHED',
        versionLock,
        changeLog: editingFormId ? '表单设计器保存新版本' : '新建低代码表单',
      });
    },
    onSuccess: (saved) => {
      setEditingFormId(saved.formId);
      setVersionLock(saved.versionLock);
      toast({ message: `表单已保存（v${saved.version ?? 1}）`, state: 'success' });
      void listQuery.refetch();
    },
    onError: (err) => toast({ message: err instanceof Error ? err.message : '保存表单失败', state: 'error' }),
  });

  const rollbackMutation = useMutation({
    mutationFn: (version: number) => rollbackFormVersion(versionTarget!.formId, version, '版本抽屉回滚'),
    onSuccess: () => {
      toast({ message: '表单已回滚至选定版本', state: 'success' });
      void versionsQuery.refetch();
      void listQuery.refetch();
    },
    onError: (err) => toast({ message: err instanceof Error ? err.message : '回滚失败', state: 'error' }),
  });

  const handleCompare = async () => {
    if (!versionTarget) return;
    try {
      const diff = await compareFormVersions(versionTarget.formId, compareFrom, compareTo);
      setDiffResult(diff);
    } catch (err) {
      toast({ message: err instanceof Error ? err.message : '对比版本失败', state: 'error' });
    }
  };

  const columns = React.useMemo<CrmTableColumn<FormDefinitionItem>[]>(
    () => [
      {
        key: 'formName',
        title: '表单名称与编码',
        width: 260,
        pinned: 'left',
        render: (row) => {
          const sm = resolveFormStatusMeta(row.status);
          return (
            <div className="flex min-w-0 items-center gap-2.5">
              <GlassFolder size="sm" tone={sm.folderTone} />
              <div className="min-w-0">
                <div className="truncate font-semibold text-foreground group-hover:text-primary">
                  {row.formName}
                </div>
                <div className="truncate text-[11px] text-slate-400">
                  {row.formKey || row.formId}
                </div>
              </div>
            </div>
          );
        },
      },
      {
        key: 'version',
        title: '版本',
        width: 88,
        render: (row) => <Badge tone="info">v{row.version ?? 1}</Badge>,
      },
      {
        key: 'status',
        title: '状态',
        width: 116,
        render: (row) => {
          const sm = resolveFormStatusMeta(row.status);
          return (
            <Badge tone={sm.tone} dot>
              {sm.label}
            </Badge>
          );
        },
      },
      {
        key: 'createTime',
        title: '更新时间',
        width: 158,
        render: (row) => (
          <span className="text-xs text-muted-foreground tabular-nums">
            {row.createTime?.slice(0, 16) || '-'}
          </span>
        ),
      },
      {
        key: 'actions',
        title: '操作',
        width: 268,
        pinned: 'right',
        resizable: false,
        align: 'right',
        render: (row) => (
          <div className="flex items-center justify-end gap-1">
            <Button variant="ghost" size="xs" onClick={() => void openDesigner(row)}>
              <IconEdit className="size-3" stroke={1.75} />
              <span>设计表单</span>
            </Button>
            <Button
              variant="ghost"
              size="xs"
              onClick={() => navigate(`/workflow/designer?formId=${encodeURIComponent(row.formId)}`)}
            >
              <IconGitMerge className="size-3" stroke={1.75} />
              <span>关联建流程</span>
            </Button>
            <Button
              variant="ghost"
              size="xs"
              onClick={() => {
                setVersionTarget(row);
                setDiffResult(null);
              }}
            >
              <IconHistory className="size-3" stroke={1.75} />
              <span>版本</span>
            </Button>
          </div>
        ),
      },
    ],
    [],
  );

  if (mode === 'DESIGN') {
    return (
      <div className="flex h-full min-h-0 flex-col">
        <PageHeader
          title={editingFormId ? `表单设计器 · ${formName}` : '新建低代码表单'}
          extraLeft={
            <div className="flex items-center gap-2">
              <Input
                value={formName}
                onChange={(e) => setFormName(e.target.value)}
                placeholder="表单名称"
                className="h-7 w-44 text-xs"
              />
              <Input
                value={formKey}
                onChange={(e) => setFormKey(e.target.value)}
                placeholder="表单唯一编码"
                className="h-7 w-40 text-xs"
              />
            </div>
          }
          actions={
            <>
              <Button variant="ghost" size="default" onClick={() => setMode('LIST')}>
                <IconArrowLeft className="size-3.5" stroke={1.75} />
                <span>返回列表</span>
              </Button>
              {editingFormId ? (
                <Button
                  variant="outline"
                  size="default"
                  onClick={() => navigate(`/workflow/designer?formId=${encodeURIComponent(editingFormId)}`)}
                >
                  <IconGitMerge className="size-3.5" stroke={1.75} />
                  <span>关联建流程</span>
                </Button>
              ) : null}
              <Button
                size="default"
                disabled={saveFormMutation.isPending}
                onClick={() => saveFormMutation.mutate()}
              >
                <IconDeviceFloppy className="size-3.5" stroke={1.75} />
                <span>保存表单</span>
              </Button>
            </>
          }
        />
        <div className="min-h-0 flex-1 overflow-hidden p-3">
          <FormDesignerCanvas fields={fields} onChange={setFields} />
        </div>
      </div>
    );
  }

  return (
    <div className="flex h-full min-h-0 flex-col">
      <PageHeader
        title="低代码表单管理"
        subtitle="可视化拖拽编排审批表单、一键绑定流程并追踪版本演进"
        badge={<Badge tone="info">共 {totalCount} 套</Badge>}
        actions={
          <>
            <Button
              variant="outline"
              size="default"
              disabled={listQuery.isFetching}
              onClick={() => void listQuery.refetch()}
            >
              <IconRefresh
                className={listQuery.isFetching ? 'size-3.5 animate-spin' : 'size-3.5'}
                stroke={1.75}
              />
              <span>刷新</span>
            </Button>
            <Button size="default" onClick={() => void openDesigner()}>
              <IconPlus className="size-3.5" stroke={2} />
              <span>新建表单</span>
            </Button>
          </>
        }
        filterBar={
          <>
            <div className="flex flex-wrap items-center gap-2.5">
              <div className="relative w-60">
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
                  placeholder="搜索表单名称或编码…"
                  className="pl-8"
                />
              </div>
              <SegmentedControl<FormStatusBucket>
                size="sm"
                value={statusFilter}
                onChange={setStatusFilter}
                options={[
                  { value: 'ALL', label: '全部', count: pageItems.length },
                  { value: 'ACTIVE', label: '正常可用', count: statusStats.active },
                  { value: 'PENDING', label: '待发布', count: statusStats.pending },
                  { value: 'FAILED', label: '异常', count: statusStats.failed },
                ]}
              />
            </div>

            <SegmentedControl<'GALLERY' | 'TABLE'>
              size="sm"
              value={viewMode}
              onChange={setViewMode}
              options={[
                { value: 'GALLERY', label: '卡片画廊', icon: <IconLayoutGrid className="size-3.5" stroke={1.8} /> },
                { value: 'TABLE', label: '高密列表', icon: <IconList className="size-3.5" stroke={1.8} /> },
              ]}
            />
          </>
        }
      />

      <div className="flex min-h-0 flex-1 flex-col gap-4 overflow-y-auto p-5">
        <KpiBoard items={kpis} />

        {viewMode === 'GALLERY' ? (
          <div className="flex min-h-0 flex-1 flex-col gap-3">
            {listQuery.isLoading ? (
              <div className="grid grid-cols-1 gap-3 sm:grid-cols-2 lg:grid-cols-3 xl:grid-cols-4">
                {Array.from({ length: 8 }).map((_, idx) => (
                  <Skeleton key={idx} className="h-[172px] rounded-[16px]" />
                ))}
              </div>
            ) : filteredItems.length === 0 ? (
              <div className="rounded-[16px] border border-border bg-card py-12">
                <Empty>
                  <EmptyIcon>
                    <IconFileDescription className="size-5" stroke={1.75} />
                  </EmptyIcon>
                  <EmptyTitle>当前筛选下暂无表单</EmptyTitle>
                  <EmptyDescription>可切换上方状态胶囊或点击右上角「新建表单」开始编排。</EmptyDescription>
                </Empty>
              </div>
            ) : (
              <div className="grid grid-cols-1 gap-3 sm:grid-cols-2 lg:grid-cols-3 xl:grid-cols-4">
                {filteredItems.map((row) => {
                  const sm = resolveFormStatusMeta(row.status);
                  return (
                    <div
                      key={row.formId}
                      onClick={() => void openDesigner(row)}
                      className="group cursor-pointer rounded-[18px] bg-[#F0F0F0] p-1 transition-colors hover:bg-[#E8E8E8] dark:bg-[#161618] dark:hover:bg-[#1E1E21]"
                    >
                      <div className="rounded-[14px] border border-[#E5E5E5] bg-card p-4 shadow-[0_1px_2px_rgba(0,0,0,0.04)] dark:border-[#2A2A2E]">
                        <div className="flex items-start justify-between gap-3">
                          <GlassFolder tone={sm.folderTone} badge={`v${row.version ?? 1}`} />
                          <Badge tone={sm.tone} dot>
                            {sm.label}
                          </Badge>
                        </div>

                        <div className="mt-3 min-w-0">
                          <h3 className="truncate text-[14px] font-medium text-foreground">
                            {row.formName}
                          </h3>
                          <div className="mt-0.5 flex items-center justify-between gap-2 text-[11.5px] text-muted-foreground">
                            <span className="truncate font-mono">{row.formKey || row.formId}</span>
                            <span className="shrink-0 tabular-nums">{row.createTime?.slice(0, 10) || '-'}</span>
                          </div>
                        </div>

                        <div
                          className="mt-3.5 flex items-center justify-between gap-1 border-t border-border pt-2.5"
                          onClick={(e) => e.stopPropagation()}
                        >
                          <Button variant="ghost" size="xs" onClick={() => void openDesigner(row)}>
                            <IconEdit className="size-3" stroke={1.75} />
                            <span>设计</span>
                          </Button>
                          <Button
                            variant="ghost"
                            size="xs"
                            onClick={() => navigate(`/workflow/designer?formId=${encodeURIComponent(row.formId)}`)}
                          >
                            <IconGitMerge className="size-3" stroke={1.75} />
                            <span>建流程</span>
                          </Button>
                          <Button
                            variant="ghost"
                            size="xs"
                            onClick={() => {
                              setVersionTarget(row);
                              setDiffResult(null);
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
                pageNum={listQuery.data?.pageNum ?? pageNum}
                pageSize={listQuery.data?.pageSize ?? pageSize}
                total={listQuery.data?.total ?? 0}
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
            trayTitle={`低代码表单清单（${filteredItems.length} / ${totalCount}）`}
            columns={columns}
            data={filteredItems}
            rowKey={(row) => row.formId}
            loading={listQuery.isLoading}
            footer={
              <Pagination
                pageNum={listQuery.data?.pageNum ?? pageNum}
                pageSize={listQuery.data?.pageSize ?? pageSize}
                total={listQuery.data?.total ?? 0}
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

      {/* 表单版本历史与回滚抽屉 */}
      <Sheet open={versionTarget !== null} onOpenChange={(o) => !o && setVersionTarget(null)}>
        <SheetContent side="right" size="md">
          {versionTarget ? (
            <>
              <SheetHeader>
                <SheetTitle>{versionTarget.formName} — 版本演进记录</SheetTitle>
                <SheetDescription>
                  表单编码：{versionTarget.formKey || versionTarget.formId} · 当前 v{versionTarget.version ?? 1}
                </SheetDescription>
              </SheetHeader>

              <div className="flex-1 space-y-4 overflow-y-auto px-5 py-4 text-xs">
                <div className="flex items-center gap-2 rounded-[10px] border border-border bg-slate-50/70 p-2.5 dark:bg-slate-900/50">
                  <Input
                    type="number"
                    value={compareFrom}
                    onChange={(e) => setCompareFrom(Number(e.target.value) || 1)}
                    className="h-7 w-20"
                  />
                  <span>对比</span>
                  <Input
                    type="number"
                    value={compareTo}
                    onChange={(e) => setCompareTo(Number(e.target.value) || 2)}
                    className="h-7 w-20"
                  />
                  <Button size="xs" variant="outline" onClick={() => void handleCompare()}>
                    对比差异
                  </Button>
                </div>

                {diffResult ? (
                  <div className="space-y-1 rounded-[10px] border border-border bg-card p-3">
                    <div className="font-semibold">
                      差异（v{diffResult.fromVersion} → v{diffResult.toVersion}）
                    </div>
                    <div className="flex flex-wrap gap-1.5">
                      <Badge tone="success">新增字段 {diffResult.addedFields?.length ?? 0}</Badge>
                      <Badge tone="danger">移除字段 {diffResult.removedFields?.length ?? 0}</Badge>
                      <Badge tone="warning">变更字段 {diffResult.modifiedFields?.length ?? 0}</Badge>
                    </div>
                  </div>
                ) : null}

                <div className="space-y-2">
                  {(versionsQuery.data?.items ?? []).map((v) => (
                    <div
                      key={`${v.formId}-${v.version}`}
                      className="flex items-center justify-between rounded-[10px] border border-border bg-card px-3 py-2.5"
                    >
                      <div>
                        <div className="flex items-center gap-1.5 font-semibold">
                          <span>v{v.version}</span>
                          {v.isLatest === 1 ? <Badge tone="success">当前最新</Badge> : null}
                          {v.isRollback === 1 ? <Badge tone="warning">回滚版</Badge> : null}
                        </div>
                        <div className="text-[11px] text-muted-foreground">
                          {v.changeLog || '版本快照'} · {v.createTime?.slice(0, 16) || '-'}
                        </div>
                      </div>
                      {v.isLatest !== 1 && v.version ? (
                        <Button
                          size="xs"
                          variant="outline"
                          disabled={rollbackMutation.isPending}
                          onClick={() => rollbackMutation.mutate(v.version!)}
                        >
                          回滚至此版
                        </Button>
                      ) : null}
                    </div>
                  ))}
                </div>
              </div>
            </>
          ) : null}
        </SheetContent>
      </Sheet>
    </div>
  );
}

export default FormManagePage;
