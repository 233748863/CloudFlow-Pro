import * as React from 'react';
import { useNavigate } from 'react-router-dom';
import { useMutation, useQuery } from '@tanstack/react-query';
import {
  IconEdit,
  IconInbox,
  IconPlus,
  IconRefresh,
  IconSearch,
  IconSparkles,
  IconTrash,
} from '@tabler/icons-react';
import { useAuth } from '@/context/AuthContext';
import { listProcessCategories } from '@/services/workflow/definitions';
import {
  createWorkflowFromTemplate,
  createWorkflowTemplate,
  deleteWorkflowTemplate,
  listTemplateTags,
  listWorkflowTemplates,
  updateWorkflowTemplate,
  type WorkflowTemplateItem,
} from '@/services/workflow/templates';
import { PageHeader } from '@/components/patterns/page-header/PageHeader';
import { FilterChips, type FilterChipOption } from '@/components/ui/filter-chips';
import { Pagination } from '@/components/ui/pagination';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Textarea } from '@/components/ui/textarea';
import { Badge } from '@/components/ui/badge';
import {
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
} from '@/components/ui/select';
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
} from '@/components/ui/dialog';
import { Empty, EmptyDescription, EmptyIcon, EmptyTitle } from '@/components/ui/empty';
import { Skeleton } from '@/components/ui/skeleton';
import { TiltCard } from '@/components/ui/tilt-card';
import { toast } from '@/components/ui/toast';

export function TemplateMarketPage() {
  const navigate = useNavigate();
  const { hasPermission } = useAuth();
  const canManage = hasPermission(['workflow:template:add', 'workflow:template:edit'], false);

  const [categoryId, setCategoryId] = React.useState('ALL');
  const [selectedTag, setSelectedTag] = React.useState('');
  const [keyword, setKeyword] = React.useState('');
  const [page, setPage] = React.useState(1);
  const [size, setSize] = React.useState(12);

  // 使用模板创建流程弹窗
  const [useTarget, setUseTarget] = React.useState<WorkflowTemplateItem | null>(null);
  const [newProcName, setNewProcName] = React.useState('');
  const [newProcKey, setNewProcKey] = React.useState('');

  // 管理员新建/编辑模板弹窗
  const [editOpen, setEditOpen] = React.useState(false);
  const [editingTpl, setEditingTpl] = React.useState<WorkflowTemplateItem | null>(null);
  const [tplName, setTplName] = React.useState('');
  const [tplDesc, setTplDesc] = React.useState('');
  const [tplCatId, setTplCatId] = React.useState('');
  const [tplTags, setTplTags] = React.useState('');

  const categoriesQuery = useQuery({
    queryKey: ['workflow', 'categories'],
    queryFn: () => listProcessCategories(),
  });

  const tagsQuery = useQuery({
    queryKey: ['workflow', 'template-tags'],
    queryFn: () => listTemplateTags(12),
  });

  const templatesQuery = useQuery({
    queryKey: ['workflow', 'templates', categoryId, selectedTag, keyword, page, size],
    queryFn: () =>
      listWorkflowTemplates({
        categoryId: categoryId === 'ALL' ? undefined : categoryId,
        tags: selectedTag || undefined,
        keyword: keyword.trim() || undefined,
        page,
        size,
      }),
    placeholderData: (prev) => prev,
  });

  const useMutationExec = useMutation({
    mutationFn: () => {
      if (!newProcName.trim()) throw new Error('请输入新流程名称');
      return createWorkflowFromTemplate(useTarget!.id, {
        processName: newProcName.trim(),
        processKey: newProcKey.trim() || undefined,
      });
    },
    onSuccess: (created) => {
      toast({ message: '已基于模板生成流程，正在进入设计器', state: 'success' });
      setUseTarget(null);
      navigate(`/workflow/designer?definitionId=${encodeURIComponent(created.definitionId)}`);
    },
    onError: (err) => toast({ message: err instanceof Error ? err.message : '创建流程失败', state: 'error' }),
  });

  const saveTplMutation = useMutation({
    mutationFn: () => {
      if (!tplName.trim()) throw new Error('模板名称不能为空');
      const payload = {
        name: tplName.trim(),
        description: tplDesc.trim() || undefined,
        categoryId: tplCatId || undefined,
        tags: tplTags
          .split(/[,，\s]+/)
          .map((t) => t.trim())
          .filter(Boolean),
        status: 'PUBLISHED',
      };
      return editingTpl
        ? updateWorkflowTemplate(editingTpl.id, payload)
        : createWorkflowTemplate(payload);
    },
    onSuccess: () => {
      toast({ message: editingTpl ? '模板已更新' : '模板已创建', state: 'success' });
      setEditOpen(false);
      void templatesQuery.refetch();
    },
    onError: (err) => toast({ message: err instanceof Error ? err.message : '保存模板失败', state: 'error' }),
  });

  const deleteTplMutation = useMutation({
    mutationFn: (id: string) => deleteWorkflowTemplate(id),
    onSuccess: () => {
      toast({ message: '模板已删除', state: 'success' });
      void templatesQuery.refetch();
    },
    onError: (err) => toast({ message: err instanceof Error ? err.message : '删除模板失败', state: 'error' }),
  });

  const categoryChips = React.useMemo<FilterChipOption<string>[]>(() => {
    const base: FilterChipOption<string>[] = [{ value: 'ALL', label: '全部分类' }];
    for (const c of categoriesQuery.data ?? []) {
      base.push({ value: String(c.categoryId), label: c.categoryName });
    }
    return base;
  }, [categoriesQuery.data]);

  const openEditDialog = (tpl?: WorkflowTemplateItem) => {
    setEditingTpl(tpl ?? null);
    setTplName(tpl?.name ?? '');
    setTplDesc(tpl?.description ?? '');
    setTplCatId(tpl?.categoryId ?? '');
    setTplTags((tpl?.tags ?? []).join(', '));
    setEditOpen(true);
  };

  const items = templatesQuery.data?.items ?? [];

  return (
    <div className="flex h-full min-h-0 flex-col">
      <PageHeader
        title="流程模板市场"
        actions={
          <>
            <Button variant="outline" size="default" onClick={() => void templatesQuery.refetch()}>
              <IconRefresh className="size-3.5" stroke={1.75} />
              <span>刷新</span>
            </Button>
            {canManage ? (
              <Button size="default" onClick={() => openEditDialog()}>
                <IconPlus className="size-3.5" stroke={2} />
                <span>新建模板</span>
              </Button>
            ) : null}
          </>
        }
        filterBar={
          <div className="flex flex-wrap items-center gap-2">
            <div className="relative w-60 shrink-0">
              <IconSearch
                className="pointer-events-none absolute left-2.5 top-1/2 size-3.5 -translate-y-1/2 text-slate-400"
                stroke={1.75}
              />
              <Input
                value={keyword}
                onChange={(e) => {
                  setKeyword(e.target.value);
                  setPage(1);
                }}
                placeholder="搜索模板名称或场景说明…"
                className="pl-8"
              />
            </div>
            <FilterChips
              options={categoryChips}
              value={categoryId}
              onChange={(v) => {
                setCategoryId(v);
                setPage(1);
              }}
            />
            {(tagsQuery.data ?? []).length > 0 ? (
              <div className="flex flex-wrap items-center gap-1">
                {(tagsQuery.data ?? []).map((tag) => (
                  <button
                    key={tag}
                    type="button"
                    onClick={() => setSelectedTag((prev) => (prev === tag ? '' : tag))}
                    className={
                      selectedTag === tag
                        ? 'rounded-full border border-primary bg-primary/10 px-2 py-0.5 text-[11px] font-medium text-primary'
                        : 'rounded-full border border-border bg-card px-2 py-0.5 text-[11px] text-muted-foreground hover:border-slate-300'
                    }
                  >
                    #{tag}
                  </button>
                ))}
              </div>
            ) : null}
          </div>
        }
      />

      <div className="min-h-0 flex-1 overflow-y-auto p-4">
        {templatesQuery.isLoading ? (
          <div className="grid grid-cols-1 gap-3 sm:grid-cols-2 lg:grid-cols-3">
            {Array.from({ length: 6 }).map((_, idx) => (
              <Skeleton key={idx} className="h-40 rounded-[8px]" />
            ))}
          </div>
        ) : items.length === 0 ? (
          <Empty className="py-20">
            <EmptyIcon>
              <IconInbox className="size-5" stroke={1.75} />
            </EmptyIcon>
            <EmptyTitle>暂无匹配的流程模板</EmptyTitle>
            <EmptyDescription>可清除筛选标签或由管理员创建新的标准模板。</EmptyDescription>
          </Empty>
        ) : (
          <div className="grid grid-cols-1 gap-3 sm:grid-cols-2 lg:grid-cols-3">
            {items.map((tpl) => (
              <TiltCard key={tpl.id} maxTilt={4.5} scale={1.012}>
                <div className="flex h-full flex-col justify-between rounded-[8px] border border-border bg-card p-4 transition-colors hover:border-primary/45">
                  <div>
                    <div className="flex items-start justify-between gap-2">
                      <div className="flex items-center gap-1.5">
                        <IconSparkles className="size-4 shrink-0 text-primary" stroke={1.75} />
                        <span className="text-[14px] font-semibold text-foreground">{tpl.name}</span>
                      </div>
                      {tpl.categoryName ? <Badge tone="neutral">{tpl.categoryName}</Badge> : null}
                    </div>
                    <p className="mt-1.5 line-clamp-2 text-xs text-muted-foreground">
                      {tpl.description || '企业级标准审批流程模板'}
                    </p>
                    {(tpl.tags ?? []).length > 0 ? (
                      <div className="mt-2.5 flex flex-wrap gap-1">
                        {(tpl.tags ?? []).map((t) => (
                          <Badge key={t} tone="info">
                            {t}
                          </Badge>
                        ))}
                      </div>
                    ) : null}
                  </div>

                  <div className="mt-4 flex items-center justify-between border-t border-border/70 pt-3">
                    <span className="text-[11px] text-muted-foreground tabular-nums">
                      已复用 {tpl.usageCount ?? 0} 次
                    </span>
                    <div className="flex items-center gap-1">
                      {canManage ? (
                        <>
                          <Button variant="ghost" size="icon-xs" onClick={() => openEditDialog(tpl)}>
                            <IconEdit className="size-3.5" stroke={1.75} />
                          </Button>
                          <Button
                            variant="ghost"
                            size="icon-xs"
                            onClick={() => deleteTplMutation.mutate(tpl.id)}
                          >
                            <IconTrash className="size-3.5 text-rose-500" stroke={1.75} />
                          </Button>
                        </>
                      ) : null}
                      <Button
                        size="xs"
                        onClick={() => {
                          setUseTarget(tpl);
                          setNewProcName(`${tpl.name}`);
                          setNewProcKey(`proc_${Date.now().toString(36)}`);
                        }}
                      >
                        使用模板
                      </Button>
                    </div>
                  </div>
                </div>
              </TiltCard>
            ))}
          </div>
        )}
      </div>

      <div className="border-t border-border bg-card">
        <Pagination
          pageNum={templatesQuery.data?.pageNum ?? page}
          pageSize={templatesQuery.data?.pageSize ?? size}
          total={templatesQuery.data?.total ?? 0}
          onPageChange={setPage}
          onPageSizeChange={(s) => {
            setSize(s);
            setPage(1);
          }}
        />
      </div>

      {/* 基于模板创建流程弹窗 */}
      <Dialog open={useTarget !== null} onOpenChange={(o) => !o && setUseTarget(null)}>
        <DialogContent>
          <DialogHeader>
            <DialogTitle>基于模板创建流程</DialogTitle>
            <DialogDescription>模板：{useTarget?.name}</DialogDescription>
          </DialogHeader>
          <div className="space-y-3 text-xs">
            <div className="space-y-1">
              <label className="font-medium text-muted-foreground">新流程名称 *</label>
              <Input value={newProcName} onChange={(e) => setNewProcName(e.target.value)} />
            </div>
            <div className="space-y-1">
              <label className="font-medium text-muted-foreground">流程编码</label>
              <Input value={newProcKey} onChange={(e) => setNewProcKey(e.target.value)} />
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" onClick={() => setUseTarget(null)}>
              取消
            </Button>
            <Button disabled={useMutationExec.isPending} onClick={() => useMutationExec.mutate()}>
              生成并进入设计器
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* 模板管理弹窗 */}
      <Dialog open={editOpen} onOpenChange={setEditOpen}>
        <DialogContent>
          <DialogHeader>
            <DialogTitle>{editingTpl ? '编辑流程模板' : '新建流程模板'}</DialogTitle>
            <DialogDescription>模板与流程定义共享同一套流程分类树。</DialogDescription>
          </DialogHeader>
          <div className="space-y-3 text-xs">
            <div className="space-y-1">
              <label className="font-medium text-muted-foreground">模板名称 *</label>
              <Input value={tplName} onChange={(e) => setTplName(e.target.value)} />
            </div>
            <div className="space-y-1">
              <label className="font-medium text-muted-foreground">所属分类</label>
              <Select
                value={tplCatId || '__NONE__'}
                onValueChange={(v) => setTplCatId(!v || v === '__NONE__' ? '' : v)}
              >
                <SelectTrigger className="w-full">
                  <SelectValue placeholder="未分类" />
                </SelectTrigger>
                <SelectContent>
                  <SelectItem value="__NONE__">未分类</SelectItem>
                  {(categoriesQuery.data ?? []).map((c) => (
                    <SelectItem key={c.categoryId} value={String(c.categoryId)}>
                      {c.categoryName}
                    </SelectItem>
                  ))}
                </SelectContent>
              </Select>
            </div>
            <div className="space-y-1">
              <label className="font-medium text-muted-foreground">标签（逗号分隔）</label>
              <Input value={tplTags} onChange={(e) => setTplTags(e.target.value)} placeholder="财务, 采购, 通用" />
            </div>
            <div className="space-y-1">
              <label className="font-medium text-muted-foreground">模板描述</label>
              <Textarea rows={3} value={tplDesc} onChange={(e) => setTplDesc(e.target.value)} />
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" onClick={() => setEditOpen(false)}>
              取消
            </Button>
            <Button disabled={saveTplMutation.isPending} onClick={() => saveTplMutation.mutate()}>
              保存模板
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>
    </div>
  );
}

export default TemplateMarketPage;
