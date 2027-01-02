import * as React from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useNavigate } from 'react-router-dom';
import {
  IconApps,
  IconDownload,
  IconSparkles,
  IconTemplate,
  IconTrash,
} from '@tabler/icons-react';
import { PageHeader } from '@/components/patterns/page-header/PageHeader';
import {
  AppDirectory,
  type AppDirectoryCategory,
  type AppDirectoryItem,
} from '@/components/ui/app-directory';
import { FilterChips } from '@/components/ui/filter-chips';
import { Badge } from '@/components/ui/badge';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Switch } from '@/components/ui/switch';
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from '@/components/ui/select';
import { Sheet, SheetContent, SheetDescription, SheetHeader, SheetTitle } from '@/components/ui/sheet';
import { Tabs, TabsContent, TabsList, TabsTrigger } from '@/components/ui/tabs';
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
} from '@/components/ui/dialog';
import { ConfirmAlertDialog } from '@/components/ui/confirm-alert';
import { Skeleton } from '@/components/ui/skeleton';
import { toast } from '@/components/ui/toast';
import { useAuth } from '@/context/AuthContext';
import {
  deleteTemplate,
  getCategoryTree,
  installTemplate,
  listDefinitions,
  listTemplates,
  previewTemplate,
  saveDefinitionAsTemplate,
} from '@/services/workflow';
import type { CategoryTreeVO, TemplateItemVO } from '@/services/workflow/types';
import { FormSchemaRenderer } from '@/components/patterns/workflow';
import { SimpleFlowCanvas } from './_components/designer/SimpleFlowCanvas';

function sumDirDefs(cat: CategoryTreeVO): number {
  const self = cat.definitionCount ?? 0;
  if (!cat.children?.length) return self;
  return self + cat.children.reduce((acc, ch) => acc + sumDirDefs(ch), 0);
}

function toDirCategories(tree: CategoryTreeVO[]): AppDirectoryCategory[] {
  return tree.map((c) => ({
    id: String(c.categoryId),
    name: c.categoryName,
    count: sumDirDefs(c),
    children: c.children?.length ? toDirCategories(c.children) : undefined,
  }));
}

function flattenCats(tree: CategoryTreeVO[], prefix = ''): Array<{ id: number; label: string }> {
  const out: Array<{ id: number; label: string }> = [];
  for (const c of tree) {
    const label = prefix ? `${prefix} / ${c.categoryName}` : c.categoryName;
    out.push({ id: c.categoryId, label });
    if (c.children?.length) out.push(...flattenCats(c.children, label));
  }
  return out;
}

export default function TemplateMarketPage() {
  const navigate = useNavigate();
  const { hasPermission } = useAuth();
  const queryClient = useQueryClient();

  const canInstall = hasPermission('workflow:template:install');
  const canManage = hasPermission('workflow:template:manage');

  const [categoryId, setCategoryId] = React.useState('ALL');
  const [source, setSource] = React.useState('ALL');
  const [sortBy, setSortBy] = React.useState('POPULAR');
  const [keyword, setKeyword] = React.useState('');

  const [previewId, setPreviewId] = React.useState<string | null>(null);
  const [installOpen, setInstallOpen] = React.useState(false);
  const [installName, setInstallName] = React.useState('');
  const [installKey, setInstallKey] = React.useState('');
  const [installCatId, setInstallCatId] = React.useState<string>('');
  const [cloneForm, setCloneForm] = React.useState(true);

  const [fromDefOpen, setFromDefOpen] = React.useState(false);
  const [sourceDefId, setSourceDefId] = React.useState('');
  const [newTplName, setNewTplName] = React.useState('');
  const [newTplDesc, setNewTplDesc] = React.useState('');

  const [deleteTarget, setDeleteTarget] = React.useState<TemplateItemVO | null>(null);

  const catQuery = useQuery({
    queryKey: ['workflow', 'categories'],
    queryFn: getCategoryTree,
    staleTime: 60_000,
  });

  const listQuery = useQuery({
    queryKey: ['workflow', 'templates', categoryId, source, sortBy, keyword],
    queryFn: () =>
      listTemplates({
        categoryId: categoryId === 'ALL' ? undefined : Number(categoryId),
        source: source === 'ALL' ? undefined : source,
        sortBy,
        keyword: keyword.trim() || undefined,
        pageNum: 1,
        pageSize: 60,
      }),
  });

  const previewQuery = useQuery({
    queryKey: ['workflow', 'template-preview', previewId],
    queryFn: () => previewTemplate(previewId!),
    enabled: Boolean(previewId),
  });

  const defsQuery = useQuery({
    queryKey: ['workflow', 'definitions', 'for-template'],
    queryFn: () => listDefinitions({ pageNum: 1, pageSize: 100 }),
    enabled: fromDefOpen,
  });

  const installMutation = useMutation({
    mutationFn: () =>
      installTemplate(previewId!, {
        processName: installName.trim(),
        processKey: installKey.trim(),
        categoryId: installCatId ? Number(installCatId) : undefined,
        cloneForm,
      }),
    onSuccess: (created) => {
      toast.success(`已克隆模板生成流程「${created.processName}」`);
      setInstallOpen(false);
      setPreviewId(null);
      void queryClient.invalidateQueries({ queryKey: ['workflow'] });
      navigate(`/workflow/designer?id=${encodeURIComponent(created.definitionId)}`);
    },
  });

  const fromDefMutation = useMutation({
    mutationFn: () =>
      saveDefinitionAsTemplate(sourceDefId, {
        name: newTplName.trim() || undefined,
        description: newTplDesc.trim() || undefined,
      }),
    onSuccess: (tpl) => {
      toast.success(`已从流程沉淀为企业模板「${tpl.name}」`);
      setFromDefOpen(false);
      setSourceDefId('');
      setNewTplName('');
      setNewTplDesc('');
      void queryClient.invalidateQueries({ queryKey: ['workflow', 'templates'] });
    },
  });

  const deleteMutation = useMutation({
    mutationFn: (tplId: string) => deleteTemplate(tplId),
    onSuccess: () => {
      toast.success('模板已删除');
      setDeleteTarget(null);
      setPreviewId(null);
      void queryClient.invalidateQueries({ queryKey: ['workflow', 'templates'] });
    },
  });

  const templates = listQuery.data?.items ?? [];
  const flatCategories = React.useMemo(() => flattenCats(catQuery.data ?? []), [catQuery.data]);
  const dirCategories: AppDirectoryCategory[] = [
    { id: 'ALL', name: '全部模板', count: listQuery.data?.total ?? templates.length, icon: <IconApps className="size-4" /> },
    ...toDirCategories(catQuery.data ?? []),
  ];

  const dirItems: AppDirectoryItem[] = templates.map((t) => ({
    id: t.templateId,
    name: t.name,
    description: t.description || `包含 ${t.nodeCount} 个流程节点与 ${t.fieldCount} 个配套表单字段`,
    categoryName: t.categoryName,
    badge: t.isSystem ? '官方预置' : '企业沉淀',
    tags: t.tags,
    metaText: `已安装 ${t.usageCount} 次`,
    icon: <IconTemplate className="size-4" stroke={1.75} />,
  }));

  const openInstallModal = () => {
    const meta = previewQuery.data?.meta;
    if (!meta) return;
    setInstallName(meta.name);
    setInstallKey(`wf_${Date.now().toString(36)}`);
    setInstallCatId(meta.categoryId ? String(meta.categoryId) : '');
    setCloneForm(true);
    setInstallOpen(true);
  };

  return (
    <div className="flex min-h-0 flex-1 flex-col">
      <PageHeader
        title="模板市场"
        subtitle="所见即所得双视图预览流程拓扑与配套低代码表单，一键克隆落地或沉淀企业最佳实践"
        actions={
          canManage ? (
            <Button type="button" size="sm" onClick={() => setFromDefOpen(true)}>
              <IconSparkles className="mr-1.5 size-3.5" />
              从已有流程沉淀模板
            </Button>
          ) : null
        }
      />

      <div className="flex min-h-0 flex-1 flex-col p-4">
        <AppDirectory
        categories={dirCategories}
        activeCategoryId={categoryId}
        onSelectCategory={setCategoryId}
        items={dirItems}
        keyword={keyword}
        onKeywordChange={setKeyword}
        searchPlaceholder="搜索模板名称、场景或标签…"
        headerRight={
          <div className="flex flex-wrap items-center gap-2">
            <FilterChips
              value={source}
              onChange={setSource}
              options={[
                { value: 'ALL', label: '全部来源' },
                { value: 'SYSTEM', label: '官方预置' },
                { value: 'CUSTOM', label: '企业沉淀' },
              ]}
            />
            <Select value={sortBy} onValueChange={setSortBy}>
              <SelectTrigger className="h-8 w-28 text-xs">
                <SelectValue />
              </SelectTrigger>
              <SelectContent>
                <SelectItem value="POPULAR">按安装热度</SelectItem>
                <SelectItem value="LATEST">按最新更新</SelectItem>
              </SelectContent>
            </Select>
          </div>
        }
        onItemClick={(item) => setPreviewId(item.id)}
      />
      </div>

      {/* 双视图预览抽屉 */}
      <Sheet open={Boolean(previewId)} onOpenChange={(o) => !o && setPreviewId(null)}>
        <SheetContent side="right" className="flex w-full max-w-[880px] flex-col gap-0 p-0 sm:max-w-[880px]">
          <SheetHeader className="border-b border-border px-6 py-4">
            <div className="flex flex-wrap items-center justify-between gap-3 pr-8">
              <div className="min-w-0">
                <SheetTitle className="truncate text-base">{previewQuery.data?.meta.name ?? '模板预览'}</SheetTitle>
                <SheetDescription className="mt-0.5 text-xs">
                  {previewQuery.data?.meta.description || '预览完整流程审批结构与配套低代码表单字段'}
                </SheetDescription>
              </div>
              <div className="flex items-center gap-2">
                {canManage && previewQuery.data?.meta && !previewQuery.data.meta.isSystem ? (
                  <Button
                    type="button"
                    variant="outline"
                    size="sm"
                    className="text-destructive hover:text-destructive"
                    onClick={() => setDeleteTarget(previewQuery.data!.meta)}
                  >
                    <IconTrash className="mr-1 size-3.5" />
                    删除
                  </Button>
                ) : null}
                {canInstall ? (
                  <Button type="button" size="sm" onClick={openInstallModal}>
                    <IconDownload className="mr-1.5 size-3.5" />
                    使用此模板
                  </Button>
                ) : null}
              </div>
            </div>
          </SheetHeader>

          {previewQuery.isLoading ? (
            <div className="space-y-4 p-6">
              <Skeleton className="h-10 w-64" />
              <Skeleton className="h-80 w-full" />
            </div>
          ) : previewQuery.data ? (
            <div className="flex min-h-0 flex-1 flex-col overflow-y-auto p-6">
              <Tabs defaultValue="flow" className="space-y-4">
                <TabsList variant="tray">
                  <TabsTrigger value="flow" className="text-xs">
                    流程结构预览 ({previewQuery.data.graph?.nodes?.length ?? 0} 节点)
                  </TabsTrigger>
                  <TabsTrigger value="form" className="text-xs">
                    配套表单预览 ({previewQuery.data.meta.fieldCount} 字段)
                  </TabsTrigger>
                  <TabsTrigger value="meta" className="text-xs">适用说明与统计</TabsTrigger>
                </TabsList>

                <TabsContent value="flow">
                  <div className="max-h-[540px] overflow-auto rounded-[12px] border border-border">
                    {previewQuery.data.graph ? (
                      <SimpleFlowCanvas graph={previewQuery.data.graph} readOnly />
                    ) : (
                      <div className="py-12 text-center text-xs text-muted-foreground">暂无流程结构定义</div>
                    )}
                  </div>
                </TabsContent>

                <TabsContent value="form">
                  <div className="rounded-[12px] border border-border bg-card p-5">
                    <FormSchemaRenderer schema={previewQuery.data.formSchema} values={{}} readOnly />
                  </div>
                </TabsContent>

                <TabsContent value="meta">
                  <div className="grid gap-3 sm:grid-cols-3">
                    <div className="rounded-[10px] border border-border bg-card p-4">
                      <div className="text-xs text-muted-foreground">累计安装次数</div>
                      <div className="mt-1 font-mono text-2xl font-semibold text-foreground">
                        {previewQuery.data.meta.usageCount}
                      </div>
                    </div>
                    <div className="rounded-[10px] border border-border bg-card p-4">
                      <div className="text-xs text-muted-foreground">内置节点数</div>
                      <div className="mt-1 font-mono text-2xl font-semibold text-foreground">
                        {previewQuery.data.meta.nodeCount}
                      </div>
                    </div>
                    <div className="rounded-[10px] border border-border bg-card p-4">
                      <div className="text-xs text-muted-foreground">配套表单字段</div>
                      <div className="mt-1 font-mono text-2xl font-semibold text-foreground">
                        {previewQuery.data.meta.fieldCount}
                      </div>
                    </div>
                  </div>
                  <div className="mt-3 flex flex-wrap gap-1.5">
                    {(previewQuery.data.meta.tags ?? []).map((t) => (
                      <Badge key={t} tone="neutral" className="text-xs">
                        {t}
                      </Badge>
                    ))}
                  </div>
                </TabsContent>
              </Tabs>
            </div>
          ) : null}
        </SheetContent>
      </Sheet>

      {/* 一键安装模板弹窗 */}
      <Dialog open={installOpen} onOpenChange={setInstallOpen}>
        <DialogContent className="max-w-md">
          <DialogHeader>
            <DialogTitle>一键克隆落地流程模板</DialogTitle>
            <DialogDescription>将自动创建全新流程草稿与配套低代码表单并跳转设计器</DialogDescription>
          </DialogHeader>
          <div className="space-y-3">
            <div className="space-y-1">
              <label className="text-xs font-medium">新流程名称</label>
              <Input value={installName} onChange={(e) => setInstallName(e.target.value)} />
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium">流程编码 (processKey)</label>
              <Input value={installKey} onChange={(e) => setInstallKey(e.target.value)} className="font-mono text-xs" />
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium">所属分类</label>
              <Select value={installCatId} onValueChange={setInstallCatId}>
                <SelectTrigger>
                  <SelectValue placeholder="选择目标分类" />
                </SelectTrigger>
                <SelectContent>
                  {flatCategories.map((c) => (
                    <SelectItem key={c.id} value={String(c.id)}>
                      {c.label}
                    </SelectItem>
                  ))}
                </SelectContent>
              </Select>
            </div>
            <div className="flex items-center justify-between text-xs">
              <span>同时克隆配套低代码表单</span>
              <Switch checked={cloneForm} onCheckedChange={setCloneForm} />
            </div>
          </div>
          <DialogFooter>
            <Button type="button" variant="outline" size="sm" onClick={() => setInstallOpen(false)}>
              取消
            </Button>
            <Button
              type="button"
              size="sm"
              disabled={!installName.trim() || !installKey.trim() || installMutation.isPending}
              onClick={() => installMutation.mutate()}
            >
              确认安装并进入设计器
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* 从已有流程沉淀模板弹窗 */}
      <Dialog open={fromDefOpen} onOpenChange={setFromDefOpen}>
        <DialogContent className="max-w-md">
          <DialogHeader>
            <DialogTitle>从已有流程沉淀为企业模板</DialogTitle>
            <DialogDescription>自动打包所选流程最新版本的流程图拓扑与关联表单 Schema</DialogDescription>
          </DialogHeader>
          <div className="space-y-3">
            <div className="space-y-1">
              <label className="text-xs font-medium">选择源流程定义</label>
              <Select value={sourceDefId} onValueChange={setSourceDefId}>
                <SelectTrigger>
                  <SelectValue placeholder="选择已配置的流程…" />
                </SelectTrigger>
                <SelectContent>
                  {(defsQuery.data?.items ?? []).map((d) => (
                    <SelectItem key={d.definitionId} value={d.definitionId}>
                      {d.processName} ({d.processKey})
                    </SelectItem>
                  ))}
                </SelectContent>
              </Select>
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium">模板名称（留空沿用流程名）</label>
              <Input value={newTplName} onChange={(e) => setNewTplName(e.target.value)} />
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium">模板说明</label>
              <Input value={newTplDesc} onChange={(e) => setNewTplDesc(e.target.value)} placeholder="简述适用业务场景…" />
            </div>
          </div>
          <DialogFooter>
            <Button type="button" variant="outline" size="sm" onClick={() => setFromDefOpen(false)}>
              取消
            </Button>
            <Button
              type="button"
              size="sm"
              disabled={!sourceDefId || fromDefMutation.isPending}
              onClick={() => fromDefMutation.mutate()}
            >
              沉淀为模板
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      <ConfirmAlertDialog
        open={Boolean(deleteTarget)}
        onOpenChange={(o) => !o && setDeleteTarget(null)}
        title="删除自定义流程模板"
        description={`确定删除模板「${deleteTarget?.name ?? ''}」吗？`}
        destructive
        confirmLabel="确认删除"
        loading={deleteMutation.isPending}
        onConfirm={() => {
          if (deleteTarget) deleteMutation.mutate(deleteTarget.templateId);
        }}
      />
    </div>
  );
}
